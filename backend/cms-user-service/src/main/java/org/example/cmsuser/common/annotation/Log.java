package org.example.cmsuser.common.annotation;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Log {
    String value() default "";          // 操作描述
    String module() default "";          // 模块名称（如“用户管理”）
}
