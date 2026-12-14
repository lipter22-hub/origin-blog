package org.example.cmsinteraction.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置（阶段 4.3：随交互域从主站迁移）。
 *
 * <p>主站有分页插件；交互域搬迁后的代码大量使用 {@code Page/IPage} 分页，
 * 因此必须注册同样的分页拦截器，否则分页查询会退化成全表查询。</p>
 */
@Configuration
public class InteractionMybatisPlusConfig {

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
