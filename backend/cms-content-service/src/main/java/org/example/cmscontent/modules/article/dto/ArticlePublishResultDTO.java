package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 发布草稿的结果
 *
 * <h3>为什么需要这个 DTO</h3>
 * <p>
 * 发布是一个"混合动作"：</p>
 * <ul>
 *   <li><b>文章域</b>负责：校验作者与状态、改 status/publishTime、存版本快照</li>
 *   <li><b>BFF 负责编排</b>：摘要为空时触发 AI 摘要、投递 AI 审核消息、
 *       同步 ES、向量化进 Milvus</li>
 * </ul>
 * <p>
 * 改前这些编排全部依赖 {@code Article} 实体（BFF 拿着实体读 content/summary）。
 * 现在由文章域把"编排需要的事实"打包返回，BFF 不再碰实体。
 * </p>
 */
@Data
public class ArticlePublishResultDTO {

    /** 文章ID */
    private Long id;

    /** 发布后的状态：1=已发布，0=仍是草稿（定时发布） */
    private Integer status;

    /** true 表示"定时发布"：本次只保存了定时时间，状态仍是草稿 */
    private boolean scheduled;

    /** true 表示摘要为空，BFF 应触发 AI 生成摘要 */
    private boolean summaryMissing;

    /** 正文纯文本（已去 HTML 标签，供 RAG 向量化使用，最多 5000 字） */
    private String plainText;
}
