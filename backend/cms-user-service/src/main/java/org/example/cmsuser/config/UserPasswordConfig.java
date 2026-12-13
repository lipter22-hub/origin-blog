package org.example.cmsuser.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器配置（阶段 4.4-A）。
 *
 * <p>用户密码校验已从主站迁到本服务；BCrypt 加密存储与主站保持一致，
 * 内部认证接口直接使用 {@link PasswordEncoder#matches} 校验。</p>
 */
@Configuration
public class UserPasswordConfig {

    /**
     * BCrypt 密码编码器（与主站历史数据兼容）
     *
     * @return 密码编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
