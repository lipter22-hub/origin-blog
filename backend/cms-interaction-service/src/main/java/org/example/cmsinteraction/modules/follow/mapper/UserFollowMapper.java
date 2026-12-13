package org.example.cmsinteraction.modules.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmsinteraction.modules.follow.entity.UserFollow;

import java.util.List;
import java.util.Map;

/**
 * 用户关注 Mapper，提供基础 CRUD 操作。
 *
 * <p>复杂查询（我关注了谁 / 谁关注了我）通过 Service 层调用 MyBatis-Plus QueryWrapper 完成；
 * 批量关注数用聚合 SQL（阶段 4.6：用户域经内部接口取数，避免跨域读表）。</p>
 */
@Mapper
public interface UserFollowMapper extends BaseMapper<UserFollow> {

    /**
     * 批量统计"关注数"（每个用户关注了多少人）
     *
     * @param userIds 用户 ID 集合（调用方保证非空）
     * @return [{userId, cnt}]
     */
    @Select("<script>SELECT follower_id AS userId, COUNT(*) AS cnt FROM cms_user_follow "
            + "WHERE follower_id IN <foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY follower_id</script>")
    List<Map<String, Object>> countFollowingGroup(@Param("userIds") List<Long> userIds);

    /**
     * 批量统计"粉丝数"（每个用户被多少人关注）
     *
     * @param userIds 用户 ID 集合（调用方保证非空）
     * @return [{userId, cnt}]
     */
    @Select("<script>SELECT followed_id AS userId, COUNT(*) AS cnt FROM cms_user_follow "
            + "WHERE followed_id IN <foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY followed_id</script>")
    List<Map<String, Object>> countFollowersGroup(@Param("userIds") List<Long> userIds);
}
