package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 文章阅读事件（Step 2b-2）
 *
 * <h3>为什么事件里带标题/封面快照</h3>
 * <p>
 * 阅读历史（交互域）要展示"我读过的文章"，需要文章标题和封面。
 * 以前 {@code cms_read_history} 查询直接 JOIN {@code cms_article}（交互域读内容域的表）。
 * 拆服务后这条 SQL 会断，所以改成：内容域在发事件时把<b>读时的标题/封面快照</b>带上，
 * 交互域写入 {@code cms_read_history.article_title/article_cover}，查询不需要再 JOIN。
 * </p>
 *
 * <h3>归属</h3>
 * <p>发布方 = 内容域（文章详情页）；消费方 = 交互域（阅读历史）。</p>
 *
 * @param userId    阅读用户 ID
 * @param articleId 文章 ID
 * @param title     文章标题（读时快照）
 * @param cover     文章封面（读时快照，可为 null）
 * @param readAtMillis 阅读时间（epoch millis）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArticleReadEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private Long articleId;
    private String title;
    private String cover;
    private long readAtMillis;
}
