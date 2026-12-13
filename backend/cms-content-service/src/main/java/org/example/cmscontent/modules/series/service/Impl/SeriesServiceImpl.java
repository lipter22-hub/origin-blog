package org.example.cmscontent.modules.series.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.series.dto.SeriesBriefDTO;
import org.example.cmscontent.modules.series.dto.SeriesCreateParam;
import org.example.cmscontent.modules.series.dto.SeriesQueryParam;
import org.example.cmscontent.modules.series.entity.Series;
import org.example.cmscontent.modules.series.entity.SeriesArticle;
import org.example.cmscontent.modules.series.mapper.SeriesArticleMapper;
import org.example.cmscontent.modules.series.mapper.SeriesMapper;
import org.example.cmscontent.modules.series.service.SeriesService;
import org.example.cmscontent.modules.series.vo.SeriesVO;
import org.example.cmscontracts.user.UserBriefDTO;
import org.example.cmscontent.client.UserBriefClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 文章系列/专栏服务实现
 * <p>
 * 提供系列的完整 CRUD、文章归属管理、导航信息查询。
 * article_count 冗余字段通过 setSql 原子更新，防止并发问题。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class SeriesServiceImpl extends ServiceImpl<SeriesMapper, Series> implements SeriesService {

    /** 独立 SLF4J logger：父类 ServiceImpl 的 log 字段是 MyBatis Log（只接受单 String），不能用于占位符 */
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(SeriesServiceImpl.class);

    private final SeriesArticleMapper seriesArticleMapper;

    /**
     * 文章模块的服务接口。
     * <p>
     * 这里【不再】直接注入 {@code ArticleMapper}，也不再 import {@code Article} 实体。
     * 原本有 3 处 {@code articleMapper.selectById(...)}：
     * <ul>
     *   <li>{@code getSeriesDetail} 渲染目录时要"标题 + 是否已发布"</li>
     *   <li>{@code getPrevNextArticle} 同上</li>
     *   <li>{@code addArticle} 只需要判断"文章存不存在"</li>
     * </ul>
     * 三处都改走 {@code articleService.getArticleBrief(id)}，只拿
     * id / title / authorId / status 四个字段，不再把整个 Article 实体搬来搬去。
     * </p>
     * <p>
     * ⚠️ 注意：这里<b>刻意保持原有的循环结构</b>（每篇文章一次查询），
     * 没有顺手改成批量查询 —— 因为批量属于"性能优化"，会改变 SQL 形态
     * （IN 语句、参数上限），要单独验证。见 CLAUDE.md 的一条：一次只做一件事。
     * </p>
     */
    private final ArticleService articleService;

    /**
     * 用户模块的服务接口（替代原来直接注入的 UserMapper）。
     * 系列模块只需要作者昵称和头像，用来填充 SeriesVO 的展示字段。
     */
    private final UserBriefClient userBriefClient;

    // ==================== 系列 CRUD ====================

    /**
     * 分页查询系列列表（管理端用）
     * <p>
     * 支持按系列名称关键词模糊搜索，结果包含作者昵称
     * </p>
     */
    private IPage<SeriesVO> pageSeriesRaw(SeriesQueryParam param) {
        LambdaQueryWrapper<Series> wrapper = new LambdaQueryWrapper<>();
        // 关键词模糊搜索系列名称
        if (StringUtils.hasText(param.getKeyword())) {
            wrapper.like(Series::getTitle, param.getKeyword());
        }
        // 按创建时间降序
        wrapper.orderByDesc(Series::getCreateTime);

        Page<Series> page = new Page<>(param.getPageNum(), param.getPageSize());
        IPage<Series> seriesPage = baseMapper.selectPage(page, wrapper);

        // 转换为 VO，填充作者信息
        return seriesPage.convert(series -> toVO(series));
    }

    /**
     * 创建系列
     * <p>
     * author_id 从当前登录用户获取，title 必填，sort 默认为 0
     * </p>
     */
    @Override
    @Transactional
    public SeriesBriefDTO createSeries(SeriesCreateParam param) {
        if (param == null || !StringUtils.hasText(param.getTitle())) {
            throw new BusinessException("系列名称不能为空");
        }
        // 阶段 1.5：入参 DTO → 实体只在模块内部流转
        Series series = new Series();
        series.setTitle(param.getTitle());
        series.setDescription(param.getDescription());
        series.setAuthorId(param.getAuthorId());
        series.setCover(param.getCover());
        series.setSort(param.getSort() != null ? param.getSort() : 0);
        series.setArticleCount(0);
        baseMapper.insert(series);

        SeriesBriefDTO brief = new SeriesBriefDTO();
        brief.setId(series.getId());
        brief.setTitle(series.getTitle());
        brief.setArticleCount(series.getArticleCount());
        return brief;
    }

    /**
     * 更新系列信息
     * <p>
     * 仅更新 title、description、cover、sort 字段
     * </p>
     */
    @Override
    public void updateSeries(Series series) {
        if (series.getId() == null) {
            throw new BusinessException("系列ID不能为空");
        }
        if (!StringUtils.hasText(series.getTitle())) {
            throw new BusinessException("系列名称不能为空");
        }
        // 用 lambdaUpdate 仅更新非空字段，避免覆盖 article_count 等
        baseMapper.updateById(series);
    }

    /**
     * 删除系列（逻辑删除）
     * <p>
     * 同时物理删除系列下的所有文章关联记录
     * </p>
     */
    @Override
    @Transactional
    public void deleteSeries(Long id) {
        Series series = baseMapper.selectById(id);
        if (series == null) {
            throw new BusinessException("系列不存在");
        }
        // 删除关联记录
        seriesArticleMapper.delete(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, id));
        // 逻辑删除系列
        baseMapper.deleteById(id);
    }

    // ==================== 用户端查询 ====================

    /**
     * 获取指定作者的所有系列
     */
    @Override
    public List<SeriesVO> getAuthorSeries(Long authorId) {
        List<Series> list = baseMapper.selectList(
                new LambdaQueryWrapper<Series>()
                        .eq(Series::getAuthorId, authorId)
                        .orderByAsc(Series::getSort)
                        .orderByDesc(Series::getCreateTime));
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /**
     * 获取系列详情（含文章列表）
     * <p>
     * 返回系列信息 + 按 sort 排序的文章简要列表
     * </p>
     */
    @Override
    public SeriesVO getSeriesDetail(Long seriesId) {
        Series series = baseMapper.selectById(seriesId);
        if (series == null) {
            throw new BusinessException("系列不存在或已删除");
        }

        SeriesVO vo = toVO(series);

        // 查询系列下的文章（按 sort 升序，同 sort 按添加时间）
        List<SeriesArticle> saList = seriesArticleMapper.selectList(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, seriesId)
                        .orderByAsc(SeriesArticle::getSort)
                        .orderByAsc(SeriesArticle::getCreateTime));

        // 一次性把整个系列的文章信息批量取回来（1 次调用，不是 N 次）
        // 这是为拆服务做的准备：拆完后这里是一次 HTTP 带一批 ID，
        // 而不是"每篇文章一次网络往返"。
        Map<Long, ArticleBriefDTO> briefMap = articleService.getArticleBriefs(
                saList.stream().map(SeriesArticle::getArticleId).collect(Collectors.toList()));

        List<SeriesVO.ArticleBrief> articles = new ArrayList<>();
        for (SeriesArticle sa : saList) {
            ArticleBriefDTO article = briefMap.get(sa.getArticleId());
            if (article != null && article.getStatus() == 1) { // 仅返回已发布的文章
                SeriesVO.ArticleBrief brief = new SeriesVO.ArticleBrief();
                brief.setId(article.getId());
                brief.setTitle(article.getTitle());
                brief.setSort(sa.getSort());
                articles.add(brief);
            }
        }
        vo.setArticles(articles);
        return vo;
    }

    /**
     * 获取系列导航信息（上一篇/下一篇）
     * <p>
     * 按 sort 排序系列中的文章，找到当前文章的位置，返回前一篇和后一篇。
     * 同时返回系列标题、总数、当前序号等信息。
     * </p>
     */
    @Override
    public SeriesVO.SeriesNav getPrevNextArticle(Long seriesId, Long articleId) {
        Series series = baseMapper.selectById(seriesId);
        if (series == null) return null;

        // 查询系列中所有文章（按 sort + createTime 排序，仅已发布）
        List<SeriesArticle> saList = seriesArticleMapper.selectList(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, seriesId)
                        .orderByAsc(SeriesArticle::getSort)
                        .orderByAsc(SeriesArticle::getCreateTime));

        // 同样批量取（原实现是循环里每篇一次）
        Map<Long, ArticleBriefDTO> briefMap = articleService.getArticleBriefs(
                saList.stream().map(SeriesArticle::getArticleId).collect(Collectors.toList()));

        // 构建已发布文章的排序列表
        List<SeriesVO.ArticleBrief> publishedArticles = new ArrayList<>();
        for (SeriesArticle sa : saList) {
            ArticleBriefDTO article = briefMap.get(sa.getArticleId());
            if (article != null && article.getStatus() == 1) {
                SeriesVO.ArticleBrief brief = new SeriesVO.ArticleBrief();
                brief.setId(article.getId());
                brief.setTitle(article.getTitle());
                brief.setSort(sa.getSort());
                publishedArticles.add(brief);
            }
        }

        // 找到当前文章的位置
        int currentIndex = -1;
        for (int i = 0; i < publishedArticles.size(); i++) {
            if (publishedArticles.get(i).getId().equals(articleId)) {
                currentIndex = i;
                break;
            }
        }

        // 构建导航对象
        SeriesVO.SeriesNav nav = new SeriesVO.SeriesNav();
        nav.setSeriesId(seriesId);
        nav.setSeriesTitle(series.getTitle());
        nav.setTotalCount(publishedArticles.size());
        nav.setCurrentIndex(currentIndex >= 0 ? currentIndex + 1 : 0); // 1-based

        // 上一篇（在列表中 index 更小的）
        if (currentIndex > 0) {
            nav.setPrev(publishedArticles.get(currentIndex - 1));
        }
        // 下一篇（在列表中 index 更大的）
        if (currentIndex >= 0 && currentIndex < publishedArticles.size() - 1) {
            nav.setNext(publishedArticles.get(currentIndex + 1));
        }

        return nav;
    }

    // ==================== 系列文章管理 ====================

    /**
     * 将文章添加到系列
     * <p>
     * 自动设置 sort = 当前最大 sort + 1，同时 article_count + 1。
     * 使用 UNIQUE KEY 防重复，已存在则抛出业务异常
     * </p>
     */
    @Override
    @Transactional
    public void addArticle(Long seriesId, Long articleId) {
        // 检查系列是否存在
        Series series = baseMapper.selectById(seriesId);
        if (series == null) {
            throw new BusinessException("系列不存在");
        }
        // 检查文章是否存在
        ArticleBriefDTO article = articleService.getArticleBrief(articleId);
        if (article == null) {
            throw new BusinessException("文章不存在");
        }

        // 检查是否已添加
        Long exists = seriesArticleMapper.selectCount(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, seriesId)
                        .eq(SeriesArticle::getArticleId, articleId));
        if (exists > 0) {
            throw new BusinessException("该文章已在系列中");
        }

        // 计算新的 sort：当前最大 sort + 1
        SeriesArticle maxSort = seriesArticleMapper.selectOne(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, seriesId)
                        .orderByDesc(SeriesArticle::getSort)
                        .last("LIMIT 1"));
        int nextSort = (maxSort != null && maxSort.getSort() != null) ? maxSort.getSort() + 1 : 0;

        // 插入关联记录
        SeriesArticle sa = new SeriesArticle();
        sa.setSeriesId(seriesId);
        sa.setArticleId(articleId);
        sa.setSort(nextSort);
        seriesArticleMapper.insert(sa);

        // article_count + 1（原子更新）
        baseMapper.update(null,
                new LambdaUpdateWrapper<Series>()
                        .eq(Series::getId, seriesId)
                        .setSql("article_count = article_count + 1"));
    }

    /**
     * 从系列中移除文章
     * <p>
     * article_count 使用 GREATEST(x-1, 0) 防止扣到负数
     * </p>
     */
    @Override
    @Transactional
    public void removeArticle(Long seriesId, Long articleId) {
        seriesArticleMapper.delete(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getSeriesId, seriesId)
                        .eq(SeriesArticle::getArticleId, articleId));

        // article_count - 1（防负数）
        baseMapper.update(null,
                new LambdaUpdateWrapper<Series>()
                        .eq(Series::getId, seriesId)
                        .setSql("article_count = GREATEST(article_count - 1, 0)"));
    }

    /**
     * 重排序系列中的文章
     * <p>
     * 按传入的 articleIds 顺序依次设置 sort = 0, 1, 2, ...
     * </p>
     */
    @Override
    @Transactional
    public void reorderArticles(Long seriesId, List<Long> articleIds) {
        for (int i = 0; i < articleIds.size(); i++) {
            seriesArticleMapper.update(null,
                    new LambdaUpdateWrapper<SeriesArticle>()
                            .eq(SeriesArticle::getSeriesId, seriesId)
                            .eq(SeriesArticle::getArticleId, articleIds.get(i))
                            .set(SeriesArticle::getSort, i));
        }
    }

    /**
     * 获取文章所属的系列ID
     * <p>
     * 一篇文章最多属于一个系列。返回 null 表示不属于任何系列。
     * </p>
     */
    @Override
    public Long getArticleSeriesId(Long articleId) {
        SeriesArticle sa = seriesArticleMapper.selectOne(
                new LambdaQueryWrapper<SeriesArticle>()
                        .eq(SeriesArticle::getArticleId, articleId)
                        .last("LIMIT 1"));
        return sa != null ? sa.getSeriesId() : null;
    }

    // ==================== 内部工具方法 ====================

    /**
     * {@inheritDoc}
     *
     * <p>只查 id / title / article_count 三列，且不查作者信息
     * （统计场景不需要昵称头像）。</p>
     */
    @Override
    public List<SeriesBriefDTO> getSeriesBriefByAuthor(Long authorId) {
        if (authorId == null) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<Series>()
                        .select(Series::getId, Series::getTitle, Series::getArticleCount)
                        .eq(Series::getAuthorId, authorId)
                        .orderByAsc(Series::getSort))
                .stream()
                .map(s -> {
                    SeriesBriefDTO brief = new SeriesBriefDTO();
                    brief.setId(s.getId());
                    brief.setTitle(s.getTitle());
                    brief.setArticleCount(s.getArticleCount());
                    return brief;
                })
                .collect(Collectors.toList());
    }

    /**
     * 将 Series 实体转换为 SeriesVO，填充作者信息
     */
    private SeriesVO toVO(Series series) {
        SeriesVO vo = new SeriesVO();
        vo.setId(series.getId());
        vo.setAuthorId(series.getAuthorId());
        vo.setTitle(series.getTitle());
        vo.setDescription(series.getDescription());
        vo.setCover(series.getCover());
        vo.setSort(series.getSort());
        vo.setArticleCount(series.getArticleCount());
        vo.setCreateTime(series.getCreateTime());
        vo.setUpdateTime(series.getUpdateTime());

        // 填充作者昵称和头像
        if (series.getAuthorId() != null) {
            UserBriefDTO author = getUserBrief(series.getAuthorId());
            if (author != null) {
                vo.setAuthorName(author.getNickname() != null ? author.getNickname() : author.getUsername());
                vo.setAuthorAvatar(author.getAvatar());
            }
        }
        return vo;
    }
    /**
     * {@inheritDoc}
     *
     * <p>只 select author_id 一列。</p>
     */
    @Override
    public Long getSeriesAuthorId(Long seriesId) {
        if (seriesId == null) {
            return null;
        }
        List<Series> rows = baseMapper.selectList(new LambdaQueryWrapper<Series>()
                .select(Series::getId, Series::getAuthorId)
                .eq(Series::getId, seriesId));
        return rows.isEmpty() ? null : rows.get(0).getAuthorId();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<SeriesVO> pageSeries(SeriesQueryParam param) {
        IPage<SeriesVO> __p = pageSeriesRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
    /**
     * 取作者精简信息（Feign 调主站内部接口 /internal/user/briefs）
     *
     * <p>迁移期降级策略：Feign 失败/主站不可用时返回 null，由调用方跳过作者名/头像填充，
     * 列表接口不因用户域故障而 500（与"读路径不因下游故障整体不可用"一致）。</p>
     *
     * @param userId 用户ID
     * @return 用户精简信息；失败或不存在时返回 null
     */
    private UserBriefDTO getUserBrief(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            Result<List<UserBriefDTO>> result = userBriefClient.getBriefs(String.valueOf(userId));
            if (result == null || result.getCode() == null || result.getCode() != 200
                    || result.getData() == null || result.getData().isEmpty()) {
                return null;
            }
            return result.getData().get(0);
        } catch (Exception e) {
            LOG.warn("查询作者信息失败（降级为不展示作者名）: userId={}, cause={}", userId, e.getMessage());
            return null;
        }
    }
}
