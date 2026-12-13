package org.example.cmscontent.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 关注关系投影表 Mapper（A1，内容域只读 cms_content.followed_author）
 *
 * <h3>表怎么来的</h3>
 * <p>
 * 由交互域 FollowChangedEvent 异步维护（见 {@code FollowChangedConsumer}）；
 * 本 Mapper 是写方（消费者）与未来查询方共用的入口。
 * </p>
 *
 * <h3>幂等设计</h3>
 * <ul>
 *   <li>关注：{@code INSERT ... ON DUPLICATE KEY UPDATE event_at = GREATEST(...)}（重复投递不产生重复行）</li>
 *   <li>取关：{@code DELETE WHERE follower_id/author_id}（重复投递无副作用）</li>
 * </ul>
 */
@Mapper
public interface FollowedAuthorMapper {

    /**
     * 关注：写入/更新投影行（幂等 UPSERT）
     *
     * @param followerId 关注者ID
     * @param authorId   被关注者ID
     * @param eventAt    事件时间戳（毫秒）
     * @return 受影响行数
     */
    @Insert("INSERT INTO followed_author (follower_id, author_id, event_at) "
            + "VALUES (#{followerId}, #{authorId}, #{eventAt}) "
            + "ON DUPLICATE KEY UPDATE event_at = GREATEST(event_at, VALUES(event_at))")
    int upsert(@Param("followerId") Long followerId,
               @Param("authorId") Long authorId,
               @Param("eventAt") long eventAt);

    /**
     * 取关：删除投影行（幂等）
     *
     * @param followerId 关注者ID
     * @param authorId   被关注者ID
     * @return 受影响行数
     */
    @Delete("DELETE FROM followed_author WHERE follower_id = #{followerId} AND author_id = #{authorId}")
    int delete(@Param("followerId") Long followerId, @Param("authorId") Long authorId);

    /**
     * 查询某用户关注的所有作者ID（供内容域"关注流"查询）
     *
     * @param followerId 关注者ID
     * @return 作者ID列表（按ID升序；无关注时为空列表）
     */
    @Select("SELECT author_id FROM followed_author WHERE follower_id = #{followerId} ORDER BY author_id")
    List<Long> listAuthorIds(@Param("followerId") Long followerId);

    /**
     * 投影表总行数（运维/对账用）
     *
     * @return 行数
     */
    @Select("SELECT COUNT(*) FROM followed_author")
    long countAll();
}
