package org.example.cmsuser.modules.user.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.vo.UserVO;

import java.util.List;


@Mapper
public interface UserMapper extends BaseMapper<User> {
    // 根据用户名查询（未删除）
    User selectByUsername(String username);

    /**
     * 分页查询用户，关联部门表，返回 UserVO
     * @param page 分页对象
     * @param wrapper 条件构造器（用于动态 SQL）
     * @return 分页结果
     */
    IPage<UserVO> selectUserVOPage(Page<?> page, @Param("ew") com.baomidou.mybatisplus.core.conditions.Wrapper<User> wrapper);

    /**
     * 推送消息给用户
     * @param offset
     * @param pageSize
     * @return
     */
//    @Select("SELECT id FROM cms_user WHERE deleted = 0 ORDER BY id LIMIT #{offset}, #{pageSize}")
    List<Long> selectUserIdsPage(@Param("offset") int offset, @Param("pageSize") int pageSize);
}
