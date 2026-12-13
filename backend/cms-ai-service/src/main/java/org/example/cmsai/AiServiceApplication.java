package org.example.cmsai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * AI 能力服务启动类（阶段 3.4）
 *
 * <h3>这个服务的边界</h3>
 * <p>
 * 只做"文本 → AI → 结果"这一类工作：
 * </p>
 * <ul>
 *   <li>RAG 索引：文章纯文本 → embedding → Milvus</li>
 *   <li>RAG 问答：问题 → 向量检索 → 拼上下文 → 大模型回答</li>
 *   <li>相似文章：文章 → 向量检索 → 相似 id 列表</li>
 *   <li>全量重建：自己的锁 + 自己的进度表 + 自己的批次循环</li>
 * </ul>
 *
 * <h3>它【不】做什么</h3>
 * <ul>
 *   <li>不认识 article / comment / user 任何业务域（不连 MySQL）</li>
 *   <li>不做鉴权、不做限流（那是主站入口的职责）</li>
 *   <li>不拼装业务数据（主站拿 id 自己拼卡片）</li>
 * </ul>
 * <p>
 * 所以它的失败不会拖垮主站：Milvus 连不上只影响本服务启动。
 * </p>
 *
 * <h3>包名</h3>
 * <p>
 * 刻意用 {@code org.example.cmsai} 而不是 {@code org.example.cmsadmin}：
 * 组件扫描天然隔离，主站的类不会混进来（公共模块靠自动配置注入，不靠扫包）。
 * </p>
 */
@SpringBootApplication
public class AiServiceApplication {

    /**
     * 启动入口
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }
}
