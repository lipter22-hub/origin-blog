package org.example.cmscontent.client;

import org.example.cmscontracts.user.UserBriefDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 用户精简信息 Feign 客户端（Step 2b-5）
 *
 * <h3>为什么内容域需要它</h3>
 * <p>
 * 内容域不能直接读 `cms_user`（跨域 SQL）。需要用户昵称/头像时（作者快照刷新、
 * 文章详情作者信息等），通过 HTTP 调主站/用户服务的内部接口：
 * </p>
 * <pre>
 *   内容域 --Feign(自动带 HMAC 签名)--> GET /internal/user/briefs?ids=1,2,3
 * </pre>
 *
 * <h3>签名</h3>
 * <p>
 * 不用手写 header：`cms-common-web` 里的 {@code CmsFeignSigningAutoConfiguration}
 * 会给所有 Feign 请求自动加 `X-Internal-Ts/Nonce/Signature`。
 * </p>
 *
 * <h3>注意</h3>
 * <p>
 * 该接口是**内部接口**：网关路由永远不暴露 `/internal/**`，外部无法访问。
 * </p>
 */
@FeignClient(name = "cms-user-service", contextId = "userBriefClient")
public interface UserBriefClient {

    /**
     * 批量查询用户精简信息
     *
     * @param ids 用户ID列表（逗号分隔，如 "1,2,3"；最多 200 个）
     * @return 用户精简信息列表
     */
    @GetMapping("/internal/user/briefs")
    org.example.cmsadmin.common.result.Result<List<UserBriefDTO>> getBriefs(
            @RequestParam("ids") String ids);
}
