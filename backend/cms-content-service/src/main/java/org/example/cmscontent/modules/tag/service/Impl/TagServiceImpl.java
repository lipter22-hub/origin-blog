package org.example.cmscontent.modules.tag.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmscontent.modules.tag.dto.TagBriefDTO;
import org.example.cmscontent.modules.tag.dto.TagUsageDTO;
import org.example.cmscontent.modules.tag.entity.ArticleTag;
import org.example.cmscontent.modules.tag.entity.Tag;
import org.example.cmscontent.modules.tag.vo.TagVO;
import org.example.cmscontent.modules.tag.mapper.ArticleTagMapper;
import org.example.cmscontent.modules.tag.mapper.TagMapper;
import org.example.cmscontent.modules.tag.service.TagService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
/**
 * 标签服务实现。
 *
 * <p>
 * <b>阶段 1.3b</b>：把 {@code cms_article_tag}（文章-标签关联）和
 * {@code cms_tag.article_count}（标签文章数冗余字段）的读写收口到这里。
 * 之前这两张表由文章模块直接操作 —— 文章模块因此必须知道
 * "关联表长什么样、标签计数怎么算"。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class TagServiceImpl extends ServiceImpl<TagMapper, Tag> implements TagService {

    private final ArticleTagMapper articleTagMapper;

    @Override
    public List<TagVO> getHotTags(int limit, Long categoryId) {
        return baseMapper.selectHotTags(limit, categoryId).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TagVO> getAllTags() {
        // 只查展示需要的三列：id / name / article_count
        return baseMapper.selectList(new LambdaQueryWrapper<Tag>()
                        .select(Tag::getId, Tag::getName, Tag::getArticleCount)
                        .orderByAsc(Tag::getName))
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**
     * Tag 实体 → 展示 VO
     *
     * @param tag 实体
     * @return 只含 id / name / articleCount 的 VO
     */
    private TagVO toVO(Tag tag) {
        TagVO vo = new TagVO();
        vo.setId(tag.getId());
        vo.setName(tag.getName());
        vo.setArticleCount(tag.getArticleCount());
        return vo;
    }

    /**
     * {@inheritDoc}
     *
     * <p>实现要点：<b>两次查询</b>（一次关联、一次标签名），而不是每篇文章查一次。
     * 这是文章列表页的热路径，之前代码就是这么做的，保持不变。</p>
     */
    @Override
    public Map<Long, List<TagBriefDTO>> getTagsByArticleIds(Collection<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> idList = articleIds.stream().filter(Objects::nonNull).collect(Collectors.toList());
        if (idList.isEmpty()) {
            return Collections.emptyMap();
        }

        // 1. 一次查出所有关联
        List<ArticleTag> mappings = articleTagMapper.selectList(
                new LambdaQueryWrapper<ArticleTag>().in(ArticleTag::getArticleId, idList));
        if (mappings.isEmpty()) {
            return Collections.emptyMap();
        }

        // 2. 一次查出所有涉及的标签名
        Set<Long> tagIds = mappings.stream().map(ArticleTag::getTagId).collect(Collectors.toSet());
        Map<Long, String> tagNameMap = baseMapper.selectBatchIds(tagIds).stream()
                .collect(Collectors.toMap(Tag::getId, Tag::getName));

        // 3. 按文章分组，组装成 DTO（对外不暴露 Tag 实体）
        Map<Long, List<TagBriefDTO>> result = new HashMap<>();
        for (ArticleTag mapping : mappings) {
            String name = tagNameMap.get(mapping.getTagId());
            if (name == null) {
                continue;   // 标签被删但关联残留：跳过，不往 VO 里塞 null
            }
            TagBriefDTO brief = new TagBriefDTO();
            brief.setId(mapping.getTagId());
            brief.setName(name);
            result.computeIfAbsent(mapping.getArticleId(), k -> new ArrayList<>()).add(brief);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * <b>这段逻辑是从 {@code ArticleServiceImpl.syncArticleTags} 原样搬过来的</b>，
     * 行为完全一致（含事务边界）：
     * </p>
     */
    @Override
    @Transactional
    public void syncArticleTags(Long articleId, List<Long> tagIds) {
        if (articleId == null) {
            return;
        }

        // 1. 记录变更前的标签ID（用于后续计数更新）
        List<ArticleTag> oldAssociations = articleTagMapper.selectList(
                new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getArticleId, articleId));
        Set<Long> affectedTagIds = new HashSet<>();
        for (ArticleTag at : oldAssociations) {
            affectedTagIds.add(at.getTagId());
        }

        // 2. 删除旧关联
        if (!oldAssociations.isEmpty()) {
            articleTagMapper.delete(new LambdaQueryWrapper<ArticleTag>()
                    .eq(ArticleTag::getArticleId, articleId));
        }

        // 3. 批量插入新关联
        if (tagIds != null && !tagIds.isEmpty()) {
            List<ArticleTag> newMappings = new ArrayList<>(tagIds.size());
            for (Long tagId : tagIds) {
                ArticleTag at = new ArticleTag();
                at.setArticleId(articleId);
                at.setTagId(tagId);
                newMappings.add(at);
                affectedTagIds.add(tagId);
            }
            // MyBatis-Plus 批量插入（默认每批 1000 条，标签数远小于此）
            articleTagMapper.insertBatch(newMappings);
        }

        // 4. 重算受影响标签的 article_count
        if (!affectedTagIds.isEmpty()) {
            // 4a. 一次 GROUP BY 查询所有受影响标签的计数
            List<Map<String, Object>> countRows = articleTagMapper.countByTagIds(affectedTagIds);
            Map<Long, Integer> countMap = new HashMap<>();
            for (Map<String, Object> row : countRows) {
                Long tagId = ((Number) row.get("tag_id")).longValue();
                int cnt = ((Number) row.get("cnt")).intValue();
                countMap.put(tagId, cnt);
            }

            // 4b. 批量查标签，设置计数后批量更新
            List<Tag> affectedTags = baseMapper.selectBatchIds(affectedTagIds);
            for (Tag tag : affectedTags) {
                tag.setArticleCount(countMap.getOrDefault(tag.getId(), 0));
            }
            updateBatchById(affectedTags);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>实现是两次批量查询 + 内存分组（关联表 + 标签名表），不逐篇文章查。</p>
     */
    @Override
    public List<TagUsageDTO> countTagUsage(Collection<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> idList = articleIds.stream().filter(Objects::nonNull).collect(Collectors.toList());
        if (idList.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. 一次查出这些文章的所有标签关联
        List<ArticleTag> mappings = articleTagMapper.selectList(
                new LambdaQueryWrapper<ArticleTag>().in(ArticleTag::getArticleId, idList));
        if (mappings.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 统计每个标签出现的次数
        Map<Long, Long> countByTag = mappings.stream()
                .collect(Collectors.groupingBy(ArticleTag::getTagId, Collectors.counting()));

        // 3. 只查 id + name，翻译成标签名
        Map<Long, String> nameMap = baseMapper.selectList(new LambdaQueryWrapper<Tag>()
                        .select(Tag::getId, Tag::getName)
                        .in(Tag::getId, countByTag.keySet()))
                .stream()
                .collect(Collectors.toMap(Tag::getId, Tag::getName));

        // 4. 组装并按次数倒序（排序口径由标签域决定）
        List<TagUsageDTO> result = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : countByTag.entrySet()) {
            String name = nameMap.get(entry.getKey());
            if (name == null) {
                continue;   // 标签被删但关联残留：跳过，不返回 "未知"
            }
            result.add(new TagUsageDTO(name, entry.getValue()));
        }
        result.sort(Comparator.comparingLong(TagUsageDTO::getCount).reversed());
        return result;
    }
}
