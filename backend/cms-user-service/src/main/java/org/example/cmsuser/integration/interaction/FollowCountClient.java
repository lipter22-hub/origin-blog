package org.example.cmsuser.integration.interaction;

import org.example.cmsadmin.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 交互域关注数 Feign 客户端（阶段 4.6）。
 *
 * <p>用户分页要显示关注数/粉丝数，但 `cms_user_follow` 归交互域；
 * user-service 不再跨域读表，改为调本接口批量取数。</p>
 */
@FeignClient(name = "cms-interaction-service", contextId = "followCountClient")
public interface FollowCountClient {

    /**
     * 批量查关注数/粉丝数
     *
     * @param ids 逗号分隔的用户 ID
     * @return 关注数列表
     */
    @GetMapping("/internal/interaction/follow/counts")
    Result<List<FollowCountDTO>> getFollowCounts(@RequestParam("ids") String ids);
}