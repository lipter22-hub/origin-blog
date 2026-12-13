package org.example.cmsinteraction.modules.comment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmsinteraction.modules.comment.entity.Comment;

/**
 * 评论 Mapper 接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，自动拥有 CRUD 方法（insert/update/delete/selectById/selectList/selectPage 等），
 * 无需手写 XML 或 SQL
 * </p>
 */
@Mapper
public interface CommentMapper extends BaseMapper<Comment> {
}