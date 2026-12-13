package org.example.cmsinteraction.modules.comment.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsinteraction.modules.comment.dto.CommentAuditDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentBriefDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentCreateParam;
import org.example.cmsinteraction.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentLikeResultDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentQueryParam;
import org.example.cmsinteraction.modules.comment.entity.Comment;
import org.example.cmsinteraction.modules.comment.vo.CommentVO;

import java.util.Collection;
import java.util.List;

/**
 * 评论服务接口
 * <p>
 * 提供评论的核心业务能力：评论树查询、新增评论/回复、管理端分页、状态切换、删除等
 * </p>
 */
public interface CommentService {

    /**
     * 获取文章的评论树（嵌套结构）
     * <p>
     * 查询指定文章下所有状态正常的评论，按创建时间升序排列，
     * 然后将平铺的评论列表构建成树形结构（parentId=null 为根评论，其余为子回复）
     * </p>
     *
     * @param articleId 文章ID
     * @return 评论树列表，每项代表一条一级评论（含其所有子回复），无评论时返回空列表
     */
    List<CommentVO> getCommentTree(Long articleId);

    /**
     * 创建评论（或回复）
     * <p>
     * 自动从 SecurityContext 获取当前登录用户作为评论者，
     * 校验文章和父评论是否存在，保存后通过 RabbitMQ 发送通知给被回复者或文章作者
     * </p>
     *
     * @param comment 评论实体（调用方只需设置 articleId、content，可选 parentId、replyToUserId）
     * @return 保存后的评论实体（含自增ID和创建时间）
     */
    CommentCreatedDTO createComment(CommentCreateParam param);

    /**
     * 管理端分页查询评论
     * <p>
     * 支持按文章ID和状态筛选，用于后台评论管理列表
     * </p>
     *
     * @param param 查询参数（页码、每页条数、文章ID、状态）
     * @return 评论分页结果（扁平列表，非树形）
     */
    PageResult<CommentVO> pageComments(CommentQueryParam param);

    /**
     * 切换评论的启用/禁用状态
     * <p>
     * 正常(1) ↔ 禁用(0)，禁用后前端不展示该评论。
     * 同时记录审核日志，更新 auditor_id 字段
     * </p>
     *
     * @param id     评论ID
     * @param reason 审核原因（审核员填写）
     * @throws org.example.cmsadmin.common.exception.BusinessException 评论不存在时抛出
     */
    void toggleStatus(Long id, String reason);

    /**
     * 逻辑删除评论
     * <p>
     * 利用 MyBatis-Plus @TableLogic，标记 deleted=1 而非物理删除。
     * 同时记录审核日志，更新 auditor_id 字段
     * </p>
     *
     * @param id     评论ID
     * @param reason 审核原因（审核员填写）
     * @throws org.example.cmsadmin.common.exception.BusinessException 评论不存在时抛出
     */
    void deleteComment(Long id, String reason);

    // ==================================================================
    // 以下是「供 AI 模块调用」的接口（阶段 1.4 新增）
    //
    // 背景：AiAuditServiceImpl 以前直接 import CommentMapper，
    // 自己 selectById 取正文、自己用 LambdaUpdateWrapper 写 ai_risk / sentiment；
    // CmsTools 也自己查 cms_comment 表。这些收口成 4 个语义方法。
    //
    // 关于「跨模块写」：updateAiRisk / updateSentiment 确实是别的模块在改
    // cms_comment 的字段 —— 但写法从"调用方拼 LambdaUpdateWrapper"
    // 变成"调用评论域的语义操作"，符合 D2/D6 的原则：
    // 字段怎么维护归表的主人，调用方只说"要做什么"。
    // ==================================================================

    /**
     * 取评论正文（供 AI 审核 / 情感分析）
     *
     * @param commentId 评论ID
     * @return id + content；评论不存在或已删除时返回 null
     */
    CommentAuditDTO getAuditContent(Long commentId);

    /**
     * 写入 AI 风险等级（审核结果）
     *
     * @param commentId 评论ID
     * @param aiRisk    风险等级文本（由 AI 接口返回，如 high / low）
     */
    void updateAiRisk(Long commentId, String aiRisk);

    /**
     * 写入情感分析结果
     *
     * @param commentId 评论ID
     * @param sentiment 0/1/2（负面/中性/正面，具体含义见项目约定）
     */
    void updateSentiment(Long commentId, Integer sentiment);

    /**
     * 查询一批文章下最新的若干条正常评论（不含评论内容）
     *
     * <p>
     * 只返回 id / articleId / userId / parentId / createTime ——
     * 没有 {@code content}，因为「最新评论提醒」场景不需要评论原文。
     * </p>
     *
     * @param articleIds 文章ID集合，允许为空
     * @param limit      最多返回条数（实现里会夹在 1..50）
     * @return 按创建时间倒序的评论精简列表；无数据时返回空列表（不返回 null）
     */
    List<CommentBriefDTO> getRecentByArticleIds(Collection<Long> articleIds, int limit);

    /**
     * 切换评论点赞状态（已点赞则取消，未点赞则点赞）
     *
     * <p>
     * <b>为什么这个逻辑必须住在评论域</b>：{@code cms_comment_like} 是评论模块的表，
     * 而"点赞状态怎么算"属于业务规则。改造前这段逻辑在 {@code PublicCommentController} 里，
     * 用 4 次 Mapper 调用 + "先 selectCount 再 insert" 实现 —— 那是典型的
     * read-modify-write 竞态（见 CLAUDE.md 第 13 条）。
     * </p>
     *
     * <p>
     * 现在的实现顺序是<b>先删再插</b>：
     * <ol>
     *   <li>先 DELETE（取消点赞），受影响行数 > 0 说明本来就点过 → 完成</li>
     *   <li>受影响行数 = 0 说明没点过 → INSERT</li>
     *   <li>INSERT 撞上唯一索引 {@code uk_comment_user} → 说明并发下已被别人插入，
     *       视为已点赞（幂等），不抛错</li>
     * </ol>
     * 整个过程没有"先查后写"，并发安全。
     * </p>
     *
     * @param commentId 评论ID
     * @param userId    当前用户ID
     * @return 切换后的状态 + 当前点赞总数
     * @throws org.example.cmsadmin.common.exception.BusinessException 评论不存在或已禁用
     */
    CommentLikeResultDTO toggleLike(Long commentId, Long userId);
    /**
     * 全站评论总数（AI 工具"有多少条评论"用）
     *
     * @return 条数
     */
    long countAllComments();
}