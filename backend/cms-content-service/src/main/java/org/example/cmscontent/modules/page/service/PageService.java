package org.example.cmscontent.modules.page.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.page.dto.PageQueryParam;
import org.example.cmscontent.modules.page.entity.CmsPage;
import org.example.cmscontent.modules.page.vo.PageVO;

/**
 * 页面管理服务。
 *
 * <p>3G 切换后页面管理整体由内容域承接：主站只保留 BFF 与交互域，
 * 因此这里补齐了之前主站从未实现的详情 / 新增 / 修改 / 删除能力
 * （历史上前端页面管理 UI 只有分页列表接口可用，编辑会 500）。</p>
 */
public interface PageService {

    /**
     * 分页查询页面列表
     *
     * @param param 查询参数
     * @return 页面列表
     */
    PageResult<PageVO> pagePages(PageQueryParam param);

    /**
     * 根据 ID 查询页面详情
     *
     * @param id 页面 ID
     * @return 页面详情
     */
    PageVO getPageById(Long id);

    /**
     * 新增页面
     *
     * @param page 页面实体
     */
    void addPage(CmsPage page);

    /**
     * 修改页面
     *
     * @param page 页面实体
     */
    void updatePage(CmsPage page);

    /**
     * 删除页面（逻辑删除）
     *
     * @param id 页面 ID
     */
    void deletePage(Long id);
}
