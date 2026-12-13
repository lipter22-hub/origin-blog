package org.example.cmscontent.modules.category.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;

import org.example.cmscontent.modules.category.entity.Category;
import org.example.cmscontent.modules.category.mapper.CategoryMapper;
import org.example.cmscontent.modules.category.service.CategoryService;
import org.example.cmscontent.modules.category.vo.CategoryTreeVO;
import org.example.cmscontent.modules.category.vo.CategoryVO;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {

    private final CategoryMapper categoryMapper;

    /**
     * 获取分类树
     *
     * @param name
     * @param status
     * @return
     */
    @Override
    public List<CategoryTreeVO> getCategoryTree(String name, Integer status) {
        List<Category> all = categoryMapper.selectAllOrderBySort();
        // 如果有过滤条件，先过滤
        if (StringUtils.hasText(name) || status != null) {
            all = all.stream().filter(c -> {
                boolean match = true;
                if (StringUtils.hasText(name) && !c.getName().contains(name)) {
                    match = false;
                }
                if (status != null && !c.getStatus().equals(status)) {
                    match = false;
                }
                return match;
            }).collect(Collectors.toList());
        }
        // 构建树
        return buildTree(all, 0L);
    }

    /**
     * 删除分类
     *
     * @param id
     */
    @Override
    @CacheEvict(value = "categoryList", allEntries = true)
    public void deleteById(Long id) {
        // 判断 如果分类下有子类 则抛出异常
        if (categoryMapper.countByParentId(id) > 0) {
            throw new BusinessException("该分类下有子类，不可删除");
        }
        // 如果这个分类下有文章 则抛出异常
        // 走文章模块的服务接口，而不是直接查 cms_article 表
        if (categoryMapper.countArticlesByCategoryId(id) > 0) {
            throw new BusinessException("该分类下有文章，不可删除");
        }
        // 删除分类
        categoryMapper.deleteById(id);

    }

    /**
     * 获取所有分类列表（缓存 1 小时）
     * <p>
     * 分类数据变动频率极低，缓存 1 小时可大幅减少数据库查询。
     * 新增/修改/删除分类时需手动清除缓存
     * </p>
     *
     * @return 所有分类实体列表
     */
    @Override
    @Cacheable(value = "categoryList", key = "'all'")
    public List<CategoryVO> getCategoryList() {
        // 阶段 1.5：对外只返回 id + name（CategoryVO），不再交 Category 实体
        // ⚠️ 缓存里存的类型从 List<Category> 变成了 List<CategoryVO>，
        //    部署后必须清一次 categoryList::all，否则旧缓存反序列化会失败
        return list().stream().map(c -> {
            CategoryVO vo = new CategoryVO();
            vo.setId(c.getId());
            vo.setName(c.getName());
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     *
     * <p>只查 id + name 两列（见 CLAUDE.md 第 31 条：跨模块取数必须限定列）。</p>
     */
    @Override
    public Map<Long, String> getCategoryNames(Collection<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                        .select(Category::getId, Category::getName)
                        .in(Category::getId, categoryIds))
                .stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
    }

    private List<CategoryTreeVO> buildTree(List<Category> categories, Long parentId) {
        List<CategoryTreeVO> tree = new ArrayList<>();
        for (Category cat : categories) {
            if (cat.getParentId().equals(parentId)) {
                CategoryTreeVO node = new CategoryTreeVO();
                BeanUtils.copyProperties(cat, node);
                node.setChildren(buildTree(categories, cat.getId()));
                tree.add(node);
            }
        }
        tree.sort(Comparator.comparing(CategoryTreeVO::getSort));
        return tree;
    }
    @Override
    public Category getCategory(Long id) {
        return getById(id);
    }

    @Override
    @CacheEvict(value = "categoryList", allEntries = true)
    public void createCategory(Category category) {
        save(category);
    }

    @Override
    @CacheEvict(value = "categoryList", allEntries = true)
    public void updateCategory(Category category) {
        updateById(category);
    }
}
