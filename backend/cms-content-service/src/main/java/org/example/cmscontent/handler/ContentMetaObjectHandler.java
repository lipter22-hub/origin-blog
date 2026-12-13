package org.example.cmscontent.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器（Step 3：随内容域从主站迁移）
 *
 * <p>
 * 内容域实体（Article/Tag/Category/Series/Page/Attachment 等）有
 * {@code @TableField(fill = FieldFill.INSERT/INSERT_UPDATE)} 标注的
 * createTime/updateTime 字段，必须有本处理器，否则插入时这些字段为 null。
 * </p>
 */
@Component
public class ContentMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }
}
