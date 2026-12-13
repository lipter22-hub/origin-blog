package org.example.cmscontent.modules.article.service;

import org.example.cmscontent.modules.article.entity.ArticleVersion;
import org.example.cmscontent.modules.article.vo.ArticleVersionVO;

import java.util.List;

/**
 * 文章版本历史服务
 */
public interface ArticleVersionService {

    /**
     * 保存版本快照
     *
     * @param articleId      文章ID
     * @param title          当前标题
     * @param content        当前正文HTML
     * @param contentMarkdown 当前Markdown原文
     * @param changeNote     变更备注
     * @return 新版本号
     */
    int saveVersion(Long articleId, String title, String content, String contentMarkdown, String changeNote);

    /**
     * 获取文章的所有版本（按版本号降序）
     *
     * @param articleId 文章ID
     * @return 版本列表
     */
    List<ArticleVersionVO> getVersions(Long articleId);

    /**
     * 获取指定版本详情
     *
     * @param versionId 版本ID
     * @return 版本详情
     */
    ArticleVersionVO getVersionDetail(Long versionId);
}
