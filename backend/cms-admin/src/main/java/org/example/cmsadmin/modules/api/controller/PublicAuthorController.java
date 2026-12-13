package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.article.vo.TopAuthorVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端作者公开 API
 * <p>
 * 提供活跃作者排行榜查询，用于用户端右侧"作者榜"展示
 * </p>
 */
@RestController
@RequestMapping("/public/authors")
@RequiredArgsConstructor
public class PublicAuthorController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    /**
     * 获取活跃作者 Top10（按已发布文章数降序）
     * <p>
     * 无需登录，结果缓存 1 小时
     * </p>
     *
     * @return 活跃作者列表（id、nickname、avatar、articleCount）
     */
    @GetMapping("/top")
    public Result<List<TopAuthorVO>> topAuthors() {
        List<TopAuthorVO> list = contentGateway.getTopAuthors();
        return Result.success(list);
    }
}
