package org.example.cmsinteraction.client;

import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.dto.UserEmailProfileDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 用户域内部接口 Feign 客户端（过渡期调用主站，4.4 user-service 拆出后改指向）。
 *
 * <p>交互域不能直接读 {@code cms_user}。昵称/头像用 {@code /internal/user/briefs}；
 * 发送邮件用的画像（含 email）用 {@code /internal/user/email-profile/{id}}；
 * 公告广播分批取用户 ID 用 {@code /internal/user/ids}。</p>
 *
 * <p>签名由 {@code cms-common-web} 的 Feign 自动配置统一加 HMAC header，
 * {@code /internal/**} 永远不会出现在网关路由里。</p>
 */
@FeignClient(name = "cms-user-service", contextId = "interactionUserQueryClient")
public interface UserQueryClient {

    /**
     * 批量查询用户精简信息
     *
     * @param ids 用户 ID 列表（逗号分隔，最多 200 个）
     * @return 用户精简信息列表
     */
    @GetMapping("/internal/user/briefs")
    Result<List<UserBriefDTO>> briefs(@RequestParam("ids") String ids);

    /**
     * 查询单个用户精简信息
     *
     * @param id 用户 ID
     * @return 用户精简信息（不存在时 data 为 null）
     */
    @GetMapping("/internal/user/brief/{id}")
    Result<UserBriefDTO> brief(@PathVariable("id") Long id);

    /**
     * 查询邮件通知画像（含 email，仅邮件发送场景使用）
     *
     * @param id 用户 ID
     * @return 邮件画像（不存在时 data 为 null）
     */
    @GetMapping("/internal/user/email-profile/{id}")
    Result<UserEmailProfileDTO> emailProfile(@PathVariable("id") Long id);

    /**
     * 分批查询用户 ID（公告广播用）
     *
     * @param offset 偏移
     * @param size   数量
     * @return 用户 ID 列表
     */
    @GetMapping("/internal/user/ids")
    Result<List<Long>> ids(@RequestParam("offset") int offset, @RequestParam("size") int size);
}
