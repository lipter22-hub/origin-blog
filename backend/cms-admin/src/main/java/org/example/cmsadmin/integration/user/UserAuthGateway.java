package org.example.cmsadmin.integration.user;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户域认证网关（阶段 4.4-A）。
 *
 * <p>把 user-service 的内部认证结果转换成主站统一的 {@link UserPrincipal}，
 * 供两个登录入口（管理端）复用。失败统一抛 {@link BadCredentialsException}，
 * 由 Controller 转成"用户名或密码错误"。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserAuthGateway {

    private final UserServiceClient userServiceClient;

    /**
     * 校验用户名密码并返回登录身份
     *
     * @param username 用户名
     * @param password 明文密码
     * @return 登录身份（含权限）
     * @throws BadCredentialsException 用户不存在/密码错误/账号禁用/用户域不可用
     */
    public UserPrincipal authenticate(String username, String password) {
        Result<AuthUserDTO> result;
        try {
            result = userServiceClient.authenticate(new AuthCredentialsDTO(username, password));
        } catch (FeignException e) {
            log.error("调用用户域认证失败: username={}, status={}", username, e.status());
            throw new BadCredentialsException("登录服务暂不可用，请稍后重试");
        }
        if (result == null || result.getData() == null) {
            String msg = result != null && result.getMsg() != null ? result.getMsg() : "用户名或密码错误";
            throw new BadCredentialsException(msg);
        }

        AuthUserDTO dto = result.getData();
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (dto.getAuthorities() != null) {
            dto.getAuthorities().forEach(a -> authorities.add(new SimpleGrantedAuthority(a)));
        }
        // 密码不下发（UserPrincipal.password 保持 null），token 里也不放权限快照外的敏感字段
        return new UserPrincipal(
                dto.getId(),
                dto.getUsername(),
                null,
                dto.getRole(),
                dto.getAvatar(),
                dto.getNickname(),
                dto.getRoleId(),
                authorities
        );
    }
}
