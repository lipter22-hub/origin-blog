package org.example.cmscontent.modules.article.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscontent.modules.article.entity.ArticleVersion;
import org.example.cmscontent.modules.article.vo.ArticleVersionVO;
import org.example.cmscontent.modules.article.mapper.ArticleVersionMapper;
import org.example.cmscontent.modules.article.service.ArticleVersionService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 文章版本历史服务实现
 */
@Service
@RequiredArgsConstructor
public class ArticleVersionServiceImpl extends ServiceImpl<ArticleVersionMapper, ArticleVersion> implements ArticleVersionService {

    private final ArticleVersionMapper articleVersionMapper;

    @Override
    public int saveVersion(Long articleId, String title, String content, String contentMarkdown, String changeNote) {
        // 计算下一个版本号
        LambdaQueryWrapper<ArticleVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ArticleVersion::getArticleId, articleId)
                .orderByDesc(ArticleVersion::getVersion)
                .last("LIMIT 1");
        ArticleVersion latest = articleVersionMapper.selectOne(wrapper);
        int nextVersion = (latest != null ? latest.getVersion() : 0) + 1;

        ArticleVersion version = new ArticleVersion();
        version.setArticleId(articleId);
        version.setTitle(title);
        version.setContent(content != null ? content : "");
        version.setContentMarkdown(contentMarkdown != null ? contentMarkdown : "");
        version.setVersion(nextVersion);
        version.setChangeNote(changeNote);
        save(version);

        return nextVersion;
    }

    @Override
    public List<ArticleVersionVO> getVersions(Long articleId) {
        LambdaQueryWrapper<ArticleVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ArticleVersion::getArticleId, articleId)
                .orderByDesc(ArticleVersion::getVersion)
                // 列表不需要正文，只查这 5 列（正文可能几十 KB）
                .select(ArticleVersion::getId, ArticleVersion::getArticleId,
                        ArticleVersion::getVersion, ArticleVersion::getChangeNote,
                        ArticleVersion::getTitle, ArticleVersion::getCreateTime);
        return list(wrapper).stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public ArticleVersionVO getVersionDetail(Long versionId) {
        ArticleVersion version = getById(versionId);
        if (version == null) {
            throw new BusinessException("版本不存在");
        }
        return toVO(version);
    }

    /**
     * ArticleVersion 实体 → VO
     *
     * @param v 实体
     * @return 版本视图
     */
    private ArticleVersionVO toVO(ArticleVersion v) {
        ArticleVersionVO vo = new ArticleVersionVO();
        vo.setId(v.getId());
        vo.setArticleId(v.getArticleId());
        vo.setTitle(v.getTitle());
        vo.setContent(v.getContent());
        vo.setContentMarkdown(v.getContentMarkdown());
        vo.setVersion(v.getVersion());
        vo.setChangeNote(v.getChangeNote());
        vo.setCreateTime(v.getCreateTime());
        return vo;
    }
}
