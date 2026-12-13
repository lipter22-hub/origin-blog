package org.example.cmsinteraction.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器（阶段 4.3：随交互域从主站迁移）。
 *
 * <p>交互域实体中 {@code Announcement} 等使用
 * {@code @TableField(fill = FieldFill.INSERT/INSERT_UPDATE)} 标注 createTime/updateTime，
 * 必须提供本处理器，否则插入时这些字段为 null。</p>
 */
@Component
public class InteractionMetaObjectHandler implements MetaObjectHandler {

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
