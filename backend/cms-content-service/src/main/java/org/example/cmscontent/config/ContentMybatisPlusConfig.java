package org.example.cmscontent.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置（Step 3：随内容域从主站迁移）
 *
 * <p>
 * 主站有 {@code MybatisPlusConfig} 提供分页插件；内容域搬迁后的代码大量使用
 * {@code Page/IPage} 分页，因此必须有同样的分页拦截器，否则分页查询会退化成全表查询。
 * </p>
 *
 * <p>
 * 注意：MyBatis-Plus 3.5.9+ 的分页插件依赖已拆到 {@code mybatis-plus-jsqlparser}，
 * 所以 pom 里单独引入了它。
 * </p>
 */
@Configuration
public class ContentMybatisPlusConfig {

    /**
     * 注册 MyBatis-Plus 拦截器（分页）
     *
     * @return 拦截器链
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 统一硬上限，避免公开接口传入超大 pageSize 拖垮数据库
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(100L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
