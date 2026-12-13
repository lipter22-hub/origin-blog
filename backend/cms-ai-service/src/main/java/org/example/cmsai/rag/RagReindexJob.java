package org.example.cmsai.rag;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.R;
import io.milvus.param.collection.*;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.example.cmsadmin.common.utils.RedisTaskStore;
import org.example.cmsadmin.common.utils.TaskView;
import org.example.cmscontracts.ai.IndexArticleCommand;
import org.example.cmscontracts.ai.ReindexAccepted;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * RAG 全量重建任务（阶段 3.4：这块能力整体从主站搬到 ai-service）
 *
 * <h3>为什么锁、进度表、批次循环都在这里</h3>
 * <p>
 * 重建是 RAG 这个能力的一部分，它的<b>状态</b>也是：
 * </p>
 * <ul>
 *   <li>锁 {@code lock:rag:reindex} —— 保证全站只有一个重建在跑</li>
 *   <li>进度表 {@code rag:reindex:task:*} —— 任务快照，任何实例都能查</li>
 *   <li>批次循环 —— 逐篇调 embedding</li>
 * </ul>
 * <p>
 * 如果只搬"逐篇索引"而把锁和循环留在主站，就会退化成<b>分布式循环</b>
 * （主站 for 循环调远程），这是微服务里明确的反模式：
 * 调用方替服务编排了本该属于服务的批处理，而且状态分裂在两处。
 * </p>
 * <p>
 * 锁与任务表用的是 {@code cms-common-redis}（与主站同一份实现，不是复制代码）。
 * </p>
 *
 * <h3>为什么采用"主站推送候选列表"而不是本服务反查</h3>
 * <p>
 * 候选列表（id + 纯文本）属于 article 域，现在还在主站。
 * 让主站一次性把清单推过来（push），比让 ai-service 反向调主站查库更干净：
 * ai-service 不需要认识 article 表，也不需要内部数据接口。
 * 代价是请求体随文章数增长（24 篇 ≈ 50KB 可接受）；
 * 将来 content-service 出现、有了正式的内部读接口，再改成分页拉取（fetch）。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagReindexJob {

    /** 任务快照命名空间（与主站阶段 2 的约定保持一致，便于排查） */
    private static final String TASK_NAMESPACE = "rag:reindex:task";

    /** 任务快照存活时间：RAG 逐篇调 embedding，给 2 小时 */
    private static final Duration TASK_TTL = Duration.ofHours(2);

    /** 全站唯一的重建闸门 */
    private static final String LOCK_KEY = "lock:rag:reindex";

    /** 锁的存活时间：必须明显大于一次全量重建的最长耗时 */
    private static final Duration LOCK_TTL = Duration.ofHours(2);

    /** 进度更新粒度：每处理 N 篇写一次 Redis（避免上千篇时每篇一次往返） */
    private static final int PROGRESS_FLUSH_EVERY = 1;

    private final RagService ragService;
    private final RedisLockHelper lockHelper;
    private final RedisTaskStore taskStore;

    @Qualifier("ragReindexExecutor")
    private final Executor executor;

    /**
     * 受理重建：抢锁 → 建任务快照 → 提交到专用线程
     *
     * @param commands 主站推来的候选文章（id + 已清洗的纯文本）
     * @return 受理结果（taskId / total / RUNNING）
     * @throws IllegalStateException 已有重建在跑（由控制器转成 409）
     */
    public ReindexAccepted start(List<IndexArticleCommand> commands) {
        String lockToken = lockHelper.tryLock(LOCK_KEY, LOCK_TTL);
        if (lockToken == null) {
            throw new IllegalStateException("已有重建任务正在执行，请稍后查询进度");
        }

        String taskId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        taskStore.create(TASK_NAMESPACE, taskId, Map.of(
                "taskId", taskId,
                "status", "RUNNING",
                "total", commands.size(),
                "indexed", 0,
                "failed", 0), TASK_TTL);

        try {
            executor.execute(() -> run(taskId, commands, lockToken));
        } catch (RuntimeException e) {
            // 线程池拒绝时必须还锁，否则要等 TTL 2 小时才能再重建
            lockHelper.unlock(LOCK_KEY, lockToken);
            throw e;
        }

        log.info("RAG 重建任务已受理: taskId={}, total={}", taskId, commands.size());
        return new ReindexAccepted(taskId, commands.size(), "RUNNING");
    }

    /**
     * 查询任务进度
     *
     * @param taskId 任务 ID
     * @return 任务视图（数字字段已还原成数字）；不存在返回 null
     */
    public Map<String, Object> status(String taskId) {
        Map<String, String> raw = taskStore.get(TASK_NAMESPACE, taskId);
        return raw == null ? null : TaskView.of(raw);
    }

    /**
     * 真正的活：逐篇索引，边跑边更新进度
     *
     * @param taskId    任务 ID
     * @param commands  候选文章
     * @param lockToken 锁令牌（释放时校验，避免误删别人的锁）
     */
    private void run(String taskId, List<IndexArticleCommand> commands, String lockToken) {
        int indexed = 0;
        int failed = 0;
        long start = System.currentTimeMillis();
        try {
            for (int i = 0; i < commands.size(); i++) {
                IndexArticleCommand cmd = commands.get(i);
                String text = cmd.getContent() == null ? "" : cmd.getContent();
                if (text.length() < 50) {
                    continue;
                }
                try {
                    if (ragService.indexArticle(cmd.getArticleId(), text)) {
                        indexed++;
                    } else {
                        failed++;
                    }
                } catch (Exception e) {
                    // 单篇失败不能让整个任务挂掉，否则一篇脏数据就白跑全量
                    failed++;
                    log.warn("重建索引失败: articleId={}", cmd.getArticleId(), e);
                }
                if ((i + 1) % PROGRESS_FLUSH_EVERY == 0) {
                    taskStore.update(TASK_NAMESPACE, taskId,
                            Map.of("indexed", indexed, "failed", failed), TASK_TTL);
                }
            }
            String finalStatus = (indexed > 0 || commands.isEmpty()) ? "SUCCESS" : "FAILED";
            taskStore.update(TASK_NAMESPACE, taskId, Map.of(
                    "status", finalStatus,
                    "indexed", indexed,
                    "failed", failed,
                    "costMs", System.currentTimeMillis() - start), TASK_TTL);
            log.info("RAG 重建完成: taskId={}, indexed={}, failed={}, cost={}ms",
                    taskId, indexed, failed, System.currentTimeMillis() - start);
        } catch (Exception e) {
            taskStore.update(TASK_NAMESPACE, taskId, Map.of(
                    "status", "FAILED",
                    "error", String.valueOf(e.getMessage()),
                    "indexed", indexed,
                    "failed", failed), TASK_TTL);
            log.error("RAG 重建任务异常终止: taskId={}", taskId, e);
        } finally {
            lockHelper.unlock(LOCK_KEY, lockToken);
        }
    }
}
