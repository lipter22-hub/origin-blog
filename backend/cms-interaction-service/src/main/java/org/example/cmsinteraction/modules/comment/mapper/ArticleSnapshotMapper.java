package org.example.cmsinteraction.modules.comment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmsinteraction.modules.comment.entity.ArticleSnapshot;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 文章快照读模型 Mapper（A2，交互域）
 *
 * <p>
 * 写操作只给 {@code ArticleSnapshotConsumer} 用；读操作给评论模块用
 * （替代原来 {@code ArticleService.getArticleBrief/getArticleTitles} 的 4 处调用）。
 * </p>
 */
@Mapper
public interface ArticleSnapshotMapper extends BaseMapper<ArticleSnapshot> {

    /**
     * 幂等 UPSERT：文章创建/更新/下架时刷新快照
     *
     * @param event 事件字段
     * @return 受影响行数
     */
    @Insert("INSERT INTO cms_article_snapshot (article_id, title, author_id, status, event_at, updated_at) "
            + "VALUES (#{articleId}, #{title}, #{authorId}, #{status}, #{eventAt}, NOW()) "
            + "ON DUPLICATE KEY UPDATE title = VALUES(title), author_id = VALUES(author_id), "
            + "status = VALUES(status), event_at = VALUES(event_at), updated_at = NOW()")
    int upsert(@Param("articleId") Long articleId,
               @Param("title") String title,
               @Param("authorId") Long authorId,
               @Param("status") Integer status,
               @Param("eventAt") long eventAt);

    /**
     * 删除快照（文章被删除时）
     *
     * @param articleId 文章ID
     * @return 受影响行数
     */
    @Delete("DELETE FROM cms_article_snapshot WHERE article_id = #{articleId}")
    int deleteSnapshot(@Param("articleId") Long articleId);

    /**
     * 批量取文章标题（评论列表展示用；替代 ArticleService.getArticleTitles）
     *
     * @param articleIds 文章ID集合（调用方保证非空）
     * @return [{articleId, title}]
     */
    @Select("<script>"
            + "SELECT article_id AS articleId, title FROM cms_article_snapshot "
            + "WHERE article_id IN "
            + "<foreach collection='articleIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectTitles(@Param("articleIds") Collection<Long> articleIds);
}
