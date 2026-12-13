package org.example.cmsadmin.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SpringDoc OpenAPI 3 配置
 * <p>
 * 访问地址：
 * <ul>
 *   <li>Swagger UI：<a href="http://localhost:8888/swagger-ui.html">http://localhost:8888/swagger-ui.html</a></li>
 *   <li>OpenAPI JSON：<a href="http://localhost:8888/v3/api-docs">http://localhost:8888/v3/api-docs</a></li>
 * </ul>
 * </p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cmsOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("源点 CMS 接口文档")
                        .description("源点内容管理系统 RESTful API 文档，包含用户端和管理端全部接口")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("CMS Team")
                                .email("admin@example.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                // JWT 认证方案
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("在下方输入 JWT Token（不含 Bearer 前缀）")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
