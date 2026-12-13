package org.example.cmscontent.modules.page.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.page.dto.PageQueryParam;
import org.example.cmscontent.modules.page.entity.CmsPage;
import org.example.cmscontent.modules.page.mapper.CmsPageMapper;
import org.example.cmscontent.modules.page.service.PageService;
import org.example.cmscontent.modules.page.vo.PageVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.stream.Collectors;

/**
 * 页面管理服务实现。
 */
@Service
@RequiredArgsConstructor
public class PageServiceImpl extends ServiceImpl<CmsPageMapper, CmsPage> implements PageService {

    private final CmsPageMapper cmsPageMapper;

    /**
     * 分页查询页面列表
     *
     * @param param 查询参数
     * @return 页面列表
     */
    private IPage<PageVO> pagePagesRaw(PageQueryParam param) {
        // 1. 分页对象
        Page<CmsPage> page = new Page<>(param.getPageNum(), param.getPageSize());

        // 2. 查询条件
        LambdaQueryWrapper<CmsPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(param.getTitle()), CmsPage::getTitle, param.getTitle())
                .eq(param.getStatus() != null, CmsPage::getStatus, param.getStatus())
                .orderByDesc(CmsPage::getUpdateTime);

        // 3. 执行查询
        Page<CmsPage> entityPage = this.page(page, wrapper);

        // 4. 转换为 VO
        Page<PageVO> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(entityPage.getRecords().stream()
                .map(entity -> {
                    PageVO vo = new PageVO();
                    BeanUtils.copyProperties(entity, vo);
                    return vo;
                })
                .collect(Collectors.toList()));
        return voPage;
    }

    /**
     * {@inheritDoc}
     *
     * <p>public 方法返回 PageResult，内部查询仍使用 MyBatis-Plus IPage。</p>
     */
    @Override
    public PageResult<PageVO> pagePages(PageQueryParam param) {
        IPage<PageVO> __p = pagePagesRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageVO getPageById(Long id) {
        CmsPage entity = this.getById(id);
        if (entity == null) {
            throw new BusinessException("页面不存在");
        }
        PageVO vo = new PageVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addPage(CmsPage page) {
        checkAliasUnique(page.getAlias(), null);
        // 新增时忽略前端可能带上的 id，交给数据库自增
        page.setId(null);
        if (!this.save(page)) {
            throw new BusinessException("新增页面失败");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updatePage(CmsPage page) {
        if (page.getId() == null) {
            throw new BusinessException("页面ID不能为空");
        }
        if (this.getById(page.getId()) == null) {
            throw new BusinessException("页面不存在");
        }
        checkAliasUnique(page.getAlias(), page.getId());
        if (!this.updateById(page)) {
            throw new BusinessException("修改页面失败");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePage(Long id) {
        if (this.getById(id) == null) {
            throw new BusinessException("页面不存在");
        }
        this.removeById(id);
    }

    /**
     * 校验页面别名唯一（别名用于前台 URL，如 about）
     *
     * @param alias     页面别名
     * @param excludeId 修改时排除自身 ID，新增时传 null
     */
    private void checkAliasUnique(String alias, Long excludeId) {
        if (!StringUtils.hasText(alias)) {
            return;
        }
        LambdaQueryWrapper<CmsPage> wrapper = new LambdaQueryWrapper<CmsPage>()
                .eq(CmsPage::getAlias, alias)
                .ne(excludeId != null, CmsPage::getId, excludeId);
        if (this.count(wrapper) > 0) {
            throw new BusinessException("页面别名已存在：" + alias);
        }
    }
}
