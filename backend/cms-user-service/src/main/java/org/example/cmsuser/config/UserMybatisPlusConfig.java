package org.example.cmsuser.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置（阶段 4.4：随用户域从主站迁移）。
 *
 * <p>用户管理大量使用分页，必须注册分页拦截器，否则分页查询退化成全表查询。</p>
 */
@Configuration
public class UserMybatisPlusConfig {

    /**
     * 注册 MyBatis-Plus 拦截器（分页）
     *
     * @return 拦截器链
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 统一硬上限，避免分页接口被超大 pageSize 放大查询
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(100L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
