package org.example.cmsinteraction.modules.comment.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsinteraction.common.mq.AiAuditMessage;
import org.example.cmsinteraction.common.event.EventPublisher;
import org.example.cmscontracts.event.CommentCountChangedEvent;
import org.example.cmscontracts.event.AuditMessage;
import org.example.cmsinteraction.common.event.AuditEventPublisher;
import org.example.cmsinteraction.modules.comment.dto.CommentAuditDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentBriefDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentCreateParam;
import org.example.cmsinteraction.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentLikeResultDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentMessage;
import org.example.cmsinteraction.modules.comment.dto.CommentQueryParam;
import org.example.cmsinteraction.modules.comment.entity.ArticleSnapshot;
import org.example.cmsinteraction.modules.comment.entity.Comment;
import org.example.cmsinteraction.modules.comment.entity.CommentLike;
import org.example.cmsinteraction.modules.comment.mapper.ArticleSnapshotMapper;
import org.example.cmsinteraction.modules.comment.mapper.CommentLikeMapper;
import org.example.cmsinteraction.modules.comment.mapper.CommentMapper;
import org.example.cmsinteraction.modules.comment.service.CommentService;
import org.example.cmsinteraction.modules.comment.vo.CommentVO;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 评论服务实现类
 * <p>
 * 核心逻辑包括：
 * <ol>
 *   <li>评论树构建：查询 → 收集用户ID → 批量查用户 → 转 VO → 按 parentId 组装树</li>
 *   <li>创建评论：从 SecurityContext 获取当前用户 → 校验文章/父评论 → 保存 → 异步发通知</li>
 *   <li>管理端分页：按文章ID/状态筛选，扁平列表</li>
 *   <li>状态切换与删除</li>
 * </ol>
 * </p>
 */
@Service
@RequiredArgsConstructor
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements CommentService {

    private final CommentMapper commentMapper;

    /** 评论点赞表（cms_comment_like）的 Mapper，属评论模块自有表 */
    private final CommentLikeMapper commentLikeMapper;

    /**
     * 文章快照读模型 Mapper（A2，2026-11-16）。
     * <p>
     * 以前这里注入的是文章模块的 {@code ArticleService}，评论模块有 4 处同步读：
     * 创建评论校验文章、禁用/删除评论取标题发审计通知、管理端评论列表批量取标题。
     * 拆服务后这条"同步读"必须断：改为内容域发 {@code ARTICLE_SNAPSHOT_CHANGED} 事件，
     * 交互域维护 {@code cms_article_snapshot} 读模型，评论模块只读本表。
     * </p>
     */
    private final ArticleSnapshotMapper articleSnapshotMapper;

    /**
     * 用户模块的服务接口。
     * <p>
     * 这里【不再】直接注入 {@code UserMapper}，也不再 import {@code User} 实体。
     * 原来有 3 处跨模块读 {@code cms_user} 表（评论树批量查、管理端列表批量查、
     * 被回复者单点查），现在统一走用户模块，只拿 nickname/avatar。
     * 用户实体里的 password/email/phone/lastLoginIp 这些敏感字段，
     * 评论模块连碰的机会都没有了。
     * </p>
     */
    private final UserService userService;
    private final RabbitTemplate rabbitTemplate;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 事件发布器：评论数变更通过事务性 outbox 发给内容域（不再直接写 cms_article）。
     * <p>内容域负责更新自己的 comment_count 字段，评论模块不再知道这个字段怎么维护。</p>
     */
    private final EventPublisher eventPublisher;

    /**
     * 获取文章的评论树
     * <p>
     * 实现步骤：
     * <ol>
     *   <li>查询文章下所有 status=1 的评论，按创建时间升序</li>
     *   <li>收集所有涉及的 userId，批量查询 cms_user 表获取昵称和头像（避免 N+1 查询）</li>
     *   <li>将 Comment 实体转为 CommentVO，填入用户信息</li>
     *   <li>按 parentId 构建树：parentId=null 的是根节点，其余挂载到对应父评论的 children 列表中</li>
     * </ol>
     * </p>
     *
     * @param articleId 文章ID
     * @return 评论树列表（一级评论 + 嵌套子回复），无评论时返回空列表
     */
    @Override
    public List<CommentVO> getCommentTree(Long articleId) {
        // 1. 查询文章下所有状态正常的评论，按发布时间正序排列
        List<Comment> allComments = list(
                new LambdaQueryWrapper<Comment>()
                        .eq(Comment::getArticleId, articleId)
                        .eq(Comment::getStatus, 1)
                        .orderByAsc(Comment::getCreateTime)
        );

        // 无评论直接返回空列表
        if (allComments.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 收集所有涉及的用户ID（评论者 + 被回复者），避免重复查询
        Set<Long> userIds = new HashSet<>();
        for (Comment c : allComments) {
            userIds.add(c.getUserId());
            if (c.getReplyToUserId() != null) {
                userIds.add(c.getReplyToUserId());
            }
        }
        // 批量查询用户信息，构建 userId → UserBriefDTO 映射
        // 走用户模块的批量接口：只拿 nickname/avatar，拿不到 password/email/phone
        Map<Long, UserBriefDTO> userMap = userService.getUserBriefs(userIds);

        // 3. 将 Comment 实体转为 CommentVO，填入昵称和头像
        List<CommentVO> voList = allComments.stream().map(c -> {
            CommentVO vo = new CommentVO();
            vo.setId(c.getId());
            vo.setArticleId(c.getArticleId());
            vo.setUserId(c.getUserId());
            // 从缓存中获取评论者信息
            UserBriefDTO commentUser = userMap.get(c.getUserId());
            vo.setUserNickname(commentUser != null ? commentUser.getNickname() : "未知用户");
            vo.setUserAvatar(commentUser != null ? commentUser.getAvatar() : null);
            vo.setParentId(c.getParentId());
            vo.setReplyToUserId(c.getReplyToUserId());
            // 如果有被回复者，设置其昵称
            if (c.getReplyToUserId() != null) {
                UserBriefDTO replyUser = userMap.get(c.getReplyToUserId());
                vo.setReplyToUserNickname(replyUser != null ? replyUser.getNickname() : "未知用户");
            }
            vo.setContent(c.getContent());
            vo.setStatus(c.getStatus());
            vo.setSentiment(c.getSentiment());
            vo.setCreateTime(c.getCreateTime());
            vo.setChildren(new ArrayList<>()); // 初始化子评论列表
            return vo;
        }).collect(Collectors.toList());

        // 4. 构建评论树：按 parentId 分组，parentId=null 作为根节点
        Map<Long, CommentVO> voMap = voList.stream()
                .collect(Collectors.toMap(CommentVO::getId, v -> v));
        List<CommentVO> roots = new ArrayList<>();
        for (CommentVO vo : voList) {
            if (vo.getParentId() == null) {
                // 一级评论 → 加入根列表
                roots.add(vo);
            } else {
                // 子回复 → 挂到父评论的 children 下
                CommentVO parent = voMap.get(vo.getParentId());
                if (parent != null) {
                    parent.getChildren().add(vo);
                }
            }
        }
        return roots;
    }

    /**
     * 创建评论（或回复）
     * <p>
     * 流程：
     * <ol>
     *   <li>从 SecurityContext 获取当前登录用户作为评论者</li>
     *   <li>校验文章是否存在</li>
     *   <li>如果是回复（parentId 不为空），校验父评论是否存在</li>
     *   <li>设置 status=1（正常）并保存到数据库</li>
     *   <li>通过 RabbitMQ 异步发送通知（不给自己发）</li>
     * </ol>
     * 整个过程在 @Transactional 事务中执行，确保数据一致性
     * </p>
     *
     * @param param 创建参数（articleId/content 必填，parentId/replyToUserId 可选）
     * @return 新评论的精简结果（id/articleId/parentId/status/createTime）
     * @throws BusinessException 用户未登录、文章不存在或父评论不存在时抛出
     */
    @Override
    @Transactional
    public CommentCreatedDTO createComment(CommentCreateParam param) {
        // 0. 参数校验 + 把入参 DTO 转成实体（实体只在模块内部流转，不出边界）
        if (param == null || param.getArticleId() == null
                || param.getContent() == null || param.getContent().isBlank()) {
            throw new BusinessException("评论内容不能为空");
        }
        Comment comment = new Comment();
        comment.setArticleId(param.getArticleId());
        comment.setContent(param.getContent());
        comment.setParentId(param.getParentId());
        comment.setReplyToUserId(param.getReplyToUserId());

        // 1. 从 Spring Security 上下文获取当前登录用户
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException("用户未登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();
        comment.setUserId(currentUser.getId());

        // 2. 校验文章是否存在，防止对不存在的文章评论
        //    走文章模块的服务接口，只取 id/title/authorId/status 四个字段
        ArticleSnapshot article = articleSnapshotMapper.selectById(comment.getArticleId());
        if (article == null) {
            throw new BusinessException("文章不存在");
        }

        // 3. 如果是回复评论，校验被回复的父评论是否存在，并扁平化到二级
        if (comment.getParentId() != null) {
            Comment parentComment = getById(comment.getParentId());
            if (parentComment == null) {
                throw new BusinessException("被回复的评论不存在");
            }
            // 扁平化：如果父评论本身也是回复（parentId != null），挂到顶级评论下
            // 避免形成 1→2→3→4 链条，保证评论只有两级：顶级 + 平铺回复
            if (parentComment.getParentId() != null) {
                comment.setParentId(parentComment.getParentId());
                // replyToUserId 保持指向被回复者，@ 语义不受影响
            }
        }

        // 4. 设置默认正常状态并保存
        comment.setStatus(1);
        save(comment);

        // 4.1 投递 AI 审核任务（阶段 1.11：不再直接调用 AI 模块）
        //
        // 改前这里是两行直接调用：
        //     aiAuditService.auditComment(comment.getId());
        //     aiAuditService.analyzeSentiment(comment.getId());
        // 那正是 comment ↔ ai 循环依赖的一半（另一半是 AI 模块要查/写评论）。
        //
        // 现在改成"发一条消息"：评论模块从此不认识 AiAuditService 这个类型，
        // 只知道有一条 ai.audit.queue。AI 服务不可用时，消息在队列里等着，
        // 评论照常发布 —— 比原来的 @Async 更抗故障（@Async 丢线程就丢任务）。
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.AI_AUDIT_EXCHANGE,
                    RabbitMQConfig.AI_AUDIT_ROUTING_KEY, AiAuditMessage.commentAudit(comment.getId()));
            rabbitTemplate.convertAndSend(RabbitMQConfig.AI_AUDIT_EXCHANGE,
                    RabbitMQConfig.AI_AUDIT_ROUTING_KEY, AiAuditMessage.commentSentiment(comment.getId()));
        } catch (Exception e) {
            // 审核是尽力而为：发消息失败不能影响评论发布
            // 注意：这里的 log 是 ServiceImpl 继承来的 MyBatis Log（只接受单个 String），
            // 不是 Slf4j 的占位符版本，所以用字符串拼接（见 G33 / 规则 33）
            log.warn("AI 审核消息投递失败，跳过审核: commentId=" + comment.getId()
                    + ", cause=" + e.getMessage());
        }

        // 5. 同步更新文章的 comment_count 冗余字段 +1（原子操作，避免列表子查询）
        //    收口到文章模块：评论模块不再知道这个字段叫什么、怎么加减
        publishCommentCountChanged(comment.getArticleId());

        // 6. 通过 RabbitMQ 异步发送评论通知
        sendCommentNotification(comment, article, currentUser);

        // 只把必要的几个字段交出去（实体不外流）
        CommentCreatedDTO created = new CommentCreatedDTO();
        created.setId(comment.getId());
        created.setArticleId(comment.getArticleId());
        created.setParentId(comment.getParentId());
        created.setStatus(comment.getStatus());
        created.setCreateTime(comment.getCreateTime());
        return created;
    }

    /**
     * 发送评论通知消息到 RabbitMQ
     * <p>
     * 通知规则：
     * <ul>
     *   <li>如果 replyToUserId 不为空 → 通知被回复的用户</li>
     *   <li>如果 replyToUserId 为空（一级评论） → 通知文章作者</li>
     *   <li>不给自己发通知（评论者 == 目标用户时跳过）</li>
     * </ul>
     * 消息通过 RabbitMQ 异步投递，由 CommentConsumer 消费并创建 Notification
     * </p>
     *
     * @param comment   已保存的评论实体
     * @param article   文章快照（交互域 cms_article_snapshot，由 ARTICLE_SNAPSHOT_CHANGED 维护）
     * @param commenter 当前评论者
     */
    /**
     * 发布"评论数变更"事件（绝对值 + 时间戳）
     *
     * <h3>为什么发绝对值而不是 ±1</h3>
     * <p>
     * outbox 是"至少一次"投递：发 ±1 的话消息重投一次计数就永久漂移。
     * 这里在<b>当前事务内</b>查一次权威值（status=1 且未删除的评论数），
     * 内容域直接覆盖写入 → 天然幂等；带时间戳让内容域丢弃乱序的旧事件。
     * </p>
     *
     * @param articleId 文章ID
     */
    private void publishCommentCountChanged(Long articleId) {
        if (articleId == null) {
            return;
        }
        Long count = commentMapper.selectCount(new LambdaQueryWrapper<Comment>()
                .eq(Comment::getArticleId, articleId)
                .eq(Comment::getStatus, 1)
                .eq(Comment::getDeleted, 0));
        eventPublisher.publish(
                "COMMENT_COUNT_CHANGED",
                RabbitMQConfig.COMMENT_COUNT_EXCHANGE,
                RabbitMQConfig.COMMENT_COUNT_ROUTING_KEY,
                new CommentCountChangedEvent(articleId, count == null ? 0L : count, System.currentTimeMillis()));
    }

    private void sendCommentNotification(Comment comment, ArticleSnapshot article, UserPrincipal commenter) {
        // 确定通知目标用户：回复时通知被回复者，一级评论时通知文章作者
        Long targetUserId;
        if (comment.getReplyToUserId() != null) {
            targetUserId = comment.getReplyToUserId();
        } else {
            targetUserId = article.getAuthorId();
        }

        // 不给自己发通知（自己回复自己或自己评论自己文章）
        if (targetUserId != null && !targetUserId.equals(commenter.getId())) {
            CommentMessage message = new CommentMessage();
            message.setCommentId(comment.getId());
            message.setArticleId(article.getArticleId());
            message.setArticleTitle(article.getTitle());
            message.setCommenterUserId(commenter.getId());
            message.setCommenterNickname(commenter.getNickname());
            message.setReplyToUserId(targetUserId);
            // 截取评论内容摘要：最多50字，超出补 "..."，用于通知消息展示
            String snippet = comment.getContent();
            if (snippet != null && snippet.length() > 50) {
                snippet = snippet.substring(0, 50) + "...";
            }
            message.setContentSnippet(snippet);
            // 发送到 RabbitMQ comment.exchange → comment.queue
            rabbitTemplate.convertAndSend(RabbitMQConfig.COMMENT_EXCHANGE, RabbitMQConfig.COMMENT_ROUTING_KEY, message);
        }
    }

    /**
     * 管理端分页查询评论
     * <p>
     * 返回扁平分页列表（非树形），支持按文章ID和状态筛选。
     * 同时批量查询用户信息填充昵称和头像，避免逐条查用户导致性能问题。
     * </p>
     *
     * @param param 查询参数（页码、每页条数、文章ID、状态）
     * @return 评论分页结果
     */
    private IPage<CommentVO> pageCommentsRaw(CommentQueryParam param) {
        // 构建分页对象和查询条件
        Page<Comment> page = new Page<>(param.getPageNum(), param.getPageSize());
        LambdaQueryWrapper<Comment> wrapper = new LambdaQueryWrapper<Comment>()
                .like(param.getKeyword() != null && !param.getKeyword().isEmpty(), Comment::getContent, param.getKeyword())
                .eq(param.getArticleId() != null, Comment::getArticleId, param.getArticleId())
                .eq(param.getStatus() != null, Comment::getStatus, param.getStatus())
                .orderByDesc(Comment::getCreateTime); // 最新评论在前

        IPage<Comment> commentPage = page(page, wrapper);

        // 批量收集用户ID，一次性查询用户信息
        // 走用户模块的批量接口（入参为空时它内部直接返回空 Map，不用在这里再判空）
        Set<Long> userIds = commentPage.getRecords().stream()
                .map(Comment::getUserId)
                .collect(Collectors.toSet());
        Map<Long, UserBriefDTO> userMap = userService.getUserBriefs(userIds);

        // 批量收集文章ID，一次性查询文章标题
        // 走文章模块的批量接口（入参为空时它内部直接返回空 Map，不用在这里再判空）
        Set<Long> articleIds = commentPage.getRecords().stream()
                .map(Comment::getArticleId)
                .collect(Collectors.toSet());
        Map<Long, String> articleTitleMap = articleIds.isEmpty()
                ? Collections.emptyMap()
                : articleSnapshotMapper.selectTitles(articleIds).stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("articleId")).longValue(),
                        m -> (String) m.get("title"),
                        (a, b) -> a));

        // 转换为 CommentVO 分页对象
        IPage<CommentVO> voPage = new Page<>(commentPage.getCurrent(), commentPage.getSize(), commentPage.getTotal());
        voPage.setRecords(commentPage.getRecords().stream().map(c -> {
            CommentVO vo = new CommentVO();
            vo.setId(c.getId());
            vo.setArticleId(c.getArticleId());
            vo.setArticleTitle(articleTitleMap.getOrDefault(c.getArticleId(), "未知文章"));
            vo.setUserId(c.getUserId());
            // 从缓存获取评论者信息
            UserBriefDTO user = userMap.get(c.getUserId());
            vo.setUserNickname(user != null ? user.getNickname() : "未知用户");
            vo.setUserAvatar(user != null ? user.getAvatar() : null);
            vo.setParentId(c.getParentId());
            vo.setReplyToUserId(c.getReplyToUserId());
            // 被回复者信息单独查询（管理端列表展示用）
            if (c.getReplyToUserId() != null) {
                UserBriefDTO replyUser = userService.getUserBrief(c.getReplyToUserId());
                vo.setReplyToUserNickname(replyUser != null ? replyUser.getNickname() : "未知用户");
            }
            vo.setContent(c.getContent());
            vo.setStatus(c.getStatus());
            vo.setSentiment(c.getSentiment());
            vo.setCreateTime(c.getCreateTime());
            return vo;
        }).collect(Collectors.toList()));

        return voPage;
    }

    /**
     * 切换评论的启用/禁用状态
     * <p>
     * 取反切换：status=1（正常）→ 0（禁用），status=0 → 1。
     * 禁用后该评论在前端评论树中不再显示。
     * 同时记录审核日志到 cms_audit_log，并更新评论的 auditor_id 字段
     * </p>
     *
     * @param id     评论ID
     * @param reason 审核原因（审核员填写）
     * @throws BusinessException 评论不存在时抛出
     */
    @Override
    @Transactional
    public void toggleStatus(Long id, String reason) {
        Comment comment = getById(id);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        // 取反切换状态，确定操作类型
        boolean isDisabling = (comment.getStatus() == 1);
        comment.setStatus(isDisabling ? 0 : 1);

        // 从 SecurityContext 获取当前操作人，记录审核员ID
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            UserPrincipal auditor = (UserPrincipal) authentication.getPrincipal();
            comment.setAuditorId(auditor.getId());

            // 写入审核记录：判断是禁用还是启用
            String action = isDisabling ? "DISABLE" : "ENABLE";
            auditEventPublisher.record("COMMENT", id, action, reason);

            // 禁用评论时，发送审计通知到 RabbitMQ → AuditConsumer → cms_notification(type=5)
            if (isDisabling) {
                ArticleSnapshot article = articleSnapshotMapper.selectById(comment.getArticleId());
                String articleTitle = article != null ? article.getTitle() : "未知文章";

                AuditMessage auditMessage = new AuditMessage();
                auditMessage.setType(5);  // 5=评论禁用
                auditMessage.setTargetUserId(comment.getUserId());  // 通知评论发布者
                auditMessage.setArticleId(comment.getArticleId());
                auditMessage.setArticleTitle(articleTitle);
                auditMessage.setReason(reason);
                auditMessage.setAuditorNickname(auditor.getNickname());
                rabbitTemplate.convertAndSend(RabbitMQConfig.AUDIT_EXCHANGE,
                        RabbitMQConfig.AUDIT_ROUTING_KEY, auditMessage);
            }
        }

        updateById(comment);

        // 同步更新文章的 comment_count：禁用 -1，启用 +1
        // 原来这里是一段三元表达式的 setSql，现在只是传一个 ±1 的增量，
        // 评论数由事件携带绝对值，内容域覆盖写入（无需 ±1 的下限保护）
        publishCommentCountChanged(comment.getArticleId());
    }

    /**
     * 逻辑删除评论
     * <p>
     * 利用 MyBatis-Plus @TableLogic 注解，removeById 实际将 deleted 字段设为 1，
     * 后续所有查询自动过滤 deleted=1 的记录。
     * 删除前先写入审核记录，并更新 auditor_id 字段
     * </p>
     *
     * @param id     评论ID
     * @param reason 审核原因（审核员填写）
     * @throws BusinessException 评论不存在时抛出
     */
    @Override
    @Transactional
    public void deleteComment(Long id, String reason) {
        Comment comment = getById(id);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }

        // 从 SecurityContext 获取当前操作人，在删除前记录审核员ID和审核日志
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            UserPrincipal auditor = (UserPrincipal) authentication.getPrincipal();
            comment.setAuditorId(auditor.getId());
            updateById(comment); // 先更新 auditor_id，再执行逻辑删除

            // 写入审核记录
            auditEventPublisher.record("COMMENT", id, "DELETE", reason);

            // 删除评论时，发送审计通知到 RabbitMQ → AuditConsumer → cms_notification(type=6)
            ArticleSnapshot article = articleSnapshotMapper.selectById(comment.getArticleId());
            String articleTitle = article != null ? article.getTitle() : "未知文章";

            AuditMessage auditMessage = new AuditMessage();
            auditMessage.setType(6);  // 6=评论删除
            auditMessage.setTargetUserId(comment.getUserId());  // 通知评论发布者
            auditMessage.setArticleId(comment.getArticleId());
            auditMessage.setArticleTitle(articleTitle);
            auditMessage.setReason(reason);
            auditMessage.setAuditorNickname(auditor.getNickname());
            rabbitTemplate.convertAndSend(RabbitMQConfig.AUDIT_EXCHANGE,
                    RabbitMQConfig.AUDIT_ROUTING_KEY, auditMessage);
        }

        // 执行 MyBatis-Plus 逻辑删除（deleted = 1）
        removeById(id);

        // 同步更新文章的 comment_count：只有删除正常状态的评论才 -1（已禁用的评论不计入评论数）
        if (comment.getStatus() == 1) {
            publishCommentCountChanged(comment.getArticleId());
        }
    }

    // ==================================================================
    // 供 AI 模块调用（阶段 1.4）
    // ==================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    public CommentAuditDTO getAuditContent(Long commentId) {
        if (commentId == null) {
            return null;
        }
        // getById 走 baseMapper，@TableLogic 会自动过滤 deleted=1
        Comment comment = getById(commentId);
        if (comment == null || comment.getContent() == null) {
            return null;
        }
        CommentAuditDTO dto = new CommentAuditDTO();
        dto.setId(comment.getId());
        dto.setContent(comment.getContent());
        return dto;
    }

    /**
     * {@inheritDoc}
     *
     * <p>原来这段是 AI 模块自己写的
     * {@code commentMapper.update(null, new LambdaUpdateWrapper<Comment>()...)}，
     * 等于让 AI 模块知道了 {@code ai_risk} 这个字段的存在。</p>
     */
    @Override
    public void updateAiRisk(Long commentId, String aiRisk) {
        if (commentId == null || aiRisk == null) {
            return;
        }
        commentMapper.update(null, new LambdaUpdateWrapper<Comment>()
                .eq(Comment::getId, commentId)
                .set(Comment::getAiRisk, aiRisk));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateSentiment(Long commentId, Integer sentiment) {
        if (commentId == null || sentiment == null) {
            return;
        }
        commentMapper.update(null, new LambdaUpdateWrapper<Comment>()
                .eq(Comment::getId, commentId)
                .set(Comment::getSentiment, sentiment));
    }

    /**
     * {@inheritDoc}
     *
     * <p>显式 select 5 列，<b>不含 content</b> —— 与 DTO 的设计保持一致
     * （见 {@link CommentBriefDTO} 的注释）。</p>
     */
    @Override
    public List<CommentBriefDTO> getRecentByArticleIds(Collection<Long> articleIds, int limit) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Collections.emptyList();
        }
        int n = Math.min(Math.max(limit, 1), 50);
        return commentMapper.selectList(new LambdaQueryWrapper<Comment>()
                        .select(Comment::getId, Comment::getArticleId, Comment::getUserId,
                                Comment::getParentId, Comment::getCreateTime)
                        .in(Comment::getArticleId, articleIds)
                        .eq(Comment::getStatus, 1)
                        .orderByDesc(Comment::getCreateTime)
                        .last("LIMIT " + n))
                .stream()
                .map(c -> {
                    CommentBriefDTO dto = new CommentBriefDTO();
                    dto.setId(c.getId());
                    dto.setArticleId(c.getArticleId());
                    dto.setUserId(c.getUserId());
                    dto.setParentId(c.getParentId());
                    dto.setCreateTime(c.getCreateTime());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * 核心是<b>不先查后写</b>：直接 DELETE 看受影响行数，
     * 只有删不到才 INSERT，INSERT 撞唯一索引就当作已点赞（幂等）。
     * </p>
     */
    @Override
    public CommentLikeResultDTO toggleLike(Long commentId, Long userId) {
        if (commentId == null || userId == null) {
            throw new BusinessException("参数不合法");
        }
        // 先校验评论：不存在或已禁用都不允许点赞
        Comment comment = getById(commentId);
        if (comment == null || comment.getStatus() == null || comment.getStatus() != 1) {
            throw new BusinessException("评论不存在或已禁用");
        }

        // ① 先尝试取消：DELETE 的受影响行数就是"原本是否点过"的答案
        int deleted = commentLikeMapper.delete(new LambdaQueryWrapper<CommentLike>()
                .eq(CommentLike::getCommentId, commentId)
                .eq(CommentLike::getUserId, userId));

        boolean liked;
        if (deleted > 0) {
            liked = false;
        } else {
            // ② 没点过 → 插入；并发下可能撞唯一索引 uk_comment_user
            CommentLike like = new CommentLike();
            like.setCommentId(commentId);
            like.setUserId(userId);
            like.setCreateTime(LocalDateTime.now());
            try {
                commentLikeMapper.insert(like);
            } catch (DuplicateKeyException e) {
                // 并发中已被另一个请求插入 —— 结果同样是"已点赞"，不算失败。
                // 注意：这里用的是 ServiceImpl 继承来的 MyBatis Log（只接受单个 String），
                // 不是 Slf4j 的占位符版本，所以用字符串拼接
                log.debug("评论点赞并发插入被唯一索引拦下，视为已点赞: commentId=" + commentId
                        + ", userId=" + userId);
            }
            liked = true;
        }

        long count = commentLikeMapper.selectCount(new LambdaQueryWrapper<CommentLike>()
                .eq(CommentLike::getCommentId, commentId));
        return new CommentLikeResultDTO(liked, count);
    }
    @Override
    public long countAllComments() {
        Long c = baseMapper.selectCount(null);
        return c != null ? c : 0L;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<CommentVO> pageComments(CommentQueryParam param) {
        IPage<CommentVO> __p = pageCommentsRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
}
