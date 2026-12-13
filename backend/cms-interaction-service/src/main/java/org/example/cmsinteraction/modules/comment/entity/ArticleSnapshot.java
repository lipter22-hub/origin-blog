package org.example.cmsinteraction.modules.comment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章快照读模型（A2，交互域私有表）
 *
 * <h3>为什么交互域要自己存一份文章标题</h3>
 * <p>
 * 评论列表要显示"评论所属文章标题"、评论通知要带文章标题/作者ID。
 * 拆服务后交互域不能读 {@code cms_article}，也不能在写路径同步调内容域。
 * 所以内容域发 ARTICLE_SNAPSHOT_CHANGED，交互域维护本表（CQRS 读模型）。
 * </p>
 *
 * <h3>维护方式</h3>
 * <p>
 * 只由 {@code ArticleSnapshotConsumer} 写入（UPSERT/DELETE），业务代码不直接写。
 * 表结构与回填脚本见 {@code deploy/migration/20261116_a2_article_snapshot.sql}。
 * </p>
 */
@Data
@TableName("cms_article_snapshot")
public class ArticleSnapshot {

    /** 文章ID（主键，与内容域文章ID一致；非自增） */
    @TableId(value = "article_id", type = IdType.INPUT)
    private Long articleId;

    /** 标题快照 */
    private String title;

    /** 作者ID快照 */
    private Long authorId;

    /** 状态快照：0=草稿 1=已发布 2=已下架 */
    private Integer status;

    /** 最近一次事件时间戳（毫秒） */
    private Long eventAt;

    /** 投影更新时间 */
    private LocalDateTime updatedAt;
}
