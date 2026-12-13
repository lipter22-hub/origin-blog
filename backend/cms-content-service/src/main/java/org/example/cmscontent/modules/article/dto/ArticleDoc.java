package org.example.cmscontent.modules.article.dto;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

/**
 * Elasticsearch 文章文档对象
 * <p>
 * 仅存储搜索相关字段，不存正文全文以减少索引体积。
 * </p>
 *
 * <h3>分词器决策（2026-11-16 清理）</h3>
 * <p>
 * 原代码声明 {@code ik_max_word/ik_smart}，但 compose 用的是<strong>官方 ES 镜像（无 IK 插件）</strong>，
 * 且 {@code deploy/Dockerfile.es} 从未被 compose 引用 —— 代码与环境三不一致。
 * 现在统一为<strong>默认 standard 分词</strong>（与当前运行环境一致）。
 * 若以后要启用中文分词：构建自定义镜像（配方已归档 docs/archive/es-ik-dockerfile.md），
 * 装上 IK 后删除索引并由应用重建，再恢复本类的 analyzer 配置。
 * </p>
 */
@Data
@Document(indexName = "cms_articles")
public class ArticleDoc {

    @Id
    private Long id;

    /** 标题（默认分词）*/
    @Field(type = FieldType.Text)
    private String title;

    /** 摘要 */
    @Field(type = FieldType.Text)
    private String summary;

    /** 正文（仅索引不存储，用于匹配） */
    @Field(type = FieldType.Text, index = true, store = false)
    private String content;

    /** 作者名 */
    @Field(type = FieldType.Keyword)
    private String authorName;

    /** 封面 */
    @Field(type = FieldType.Keyword, index = false)
    private String cover;

    /** 阅读量 */
    @Field(type = FieldType.Integer)
    private Integer views;

    /** 状态：0草稿 1发布 */
    @Field(type = FieldType.Integer)
    private Integer status;

    /** 发布时间 */
    @Field(type = FieldType.Date)
    private String publishTime;
}
