package org.example.cmscontracts.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 索引一篇文章的命令（跨服务传输）
 *
 * <h3>为什么不用 article 域的 ArticleContentDTO</h3>
 * <p>
 * {@code ArticleContentDTO} 定义在 {@code modules/article/dto}，被主站内部 12 处引用
 * （ArticleService、版本回滚、审核……）。把它搬进契约要改 12 个 import，
 * 而其中 10 处和跨服务毫无关系；而且以后 article 加字段，契约会跟着被动变化。
 * </p>
 * <p>
 * 契约只放"这次传输真正需要的东西"：文章 id + 用于向量化的纯文本。
 * 主站在边界处做一次转换（ArticleContentDTO → IndexArticleCommand）。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IndexArticleCommand {

    /**
     * 文章 ID
     */
    private Long articleId;

    /**
     * 已去除 HTML 标签的纯文本（ai-service 不再做清洗，避免两边规则不一致）
     */
    private String content;
}
