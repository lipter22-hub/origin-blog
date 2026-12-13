package org.example.cmscontent.modules.category.service;

import org.example.cmscontent.modules.category.entity.Category;
import org.example.cmscontent.modules.category.vo.CategoryTreeVO;
import org.example.cmscontent.modules.category.vo.CategoryVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface CategoryService {
    /**
     * 获取分类树
     *
     * @param name   分类名称
     * @param status 分类状态
     * @return 分类树
     */
    List<CategoryTreeVO> getCategoryTree(String name, Integer status);

    /**
     * 根据ID删除分类
     *
     * @param id
     */
    void deleteById(Long id);

    /**
     * 获取所有分类列表（供缓存用，分类数据变动频率极低）
     * <p>
     * 用于前端分类标签云和导航栏分类下拉，缓存 1 小时
     * </p>
     *
     * @return 分类实体列表
     */
    List<CategoryVO> getCategoryList();

    /**
     * 批量查询分类名称（供其他模块把 categoryId 翻译成名字）
     *
     * <p>
     * 阶段 1.4：AI 助手做「分类分布」统计时，以前直接
     * {@code categoryMapper.selectBatchIds} 拿 {@code Category} 实体。
     * 现在只返回 id→name 的 Map，分类表里的 sort / status / create_time
     * 等字段不出去。
     * </p>
     *
     * @param categoryIds 分类ID集合，允许为空
     * @return 分类ID → 名称；入参为空时返回空 Map（不返回 null）
     */
    Map<Long, String> getCategoryNames(Collection<Long> categoryIds);
    /**
     * 查单条分类（管理端详情）
     *
     * @param id 分类ID
     * @return 分类；不存在返回 null
     */
    Category getCategory(Long id);

    /**
     * 新建分类
     *
     * @param category 分类
     */
    void createCategory(Category category);

    /**
     * 修改分类
     *
     * @param category 分类
     */
    void updateCategory(Category category);
}