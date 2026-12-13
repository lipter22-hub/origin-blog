package org.example.cmsinteraction.modules.comment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmsinteraction.modules.comment.entity.CommentLike;

@Mapper
public interface CommentLikeMapper extends BaseMapper<CommentLike> {
}
