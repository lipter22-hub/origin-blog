package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 文章精简信息（供其他模块使用）
 *
 * <h3>为什么需要这个类，而不是让其他模块直接用 Article 实体</h3>
 * <p>
 * 评论模块需要"文章标题 + 作者ID"来发通知，系列模块需要"标题 + 发布状态"来渲染目录。
 * 以前它们直接 {@code import} 文章模块的 {@code Article} 实体自己查表，问题在于：
 * </p>
 * <ul>
 *   <li><b>entity 是持久层的形状</b>：表加一个字段，所有用到的模块都会被牵连</li>
 *   <li><b>绕过了文章模块的业务规则</b>：直接查表跳过了校验、缓存、事务、事件发布</li>
 *   <li><b>拆服务后代码会全部失效</b>：阶段 3 之后评论服务是独立进程，
 *       {@code Article} 实体根本不在它的 classpath 里，必须改成 Feign 返回的 DTO</li>
 * </ul>
 * <p>
 * 提供一个只含"跨模块确实需要的字段"的 DTO，等于给模块之间定了一份
 * <b>显式契约</b>：以后想改 {@code Article} 的字段，只要不动这 4 个，别的模块就不受影响。
 * </p>
 *
 * <h3>字段来源（按真实调用点确定，不多给也不少给）</h3>
 * <table border="1">
 *   <caption>各调用点需要的字段</caption>
 *   <tr><th>调用点</th><th>需要的字段</th></tr>
 *   <tr><td>评论新增时校验文章存在 + 发通知</td><td>id / title / authorId</td></tr>
 *   <tr><td>评论禁用、删除时取标题发审计通知</td><td>title</td></tr>
 *   <tr><td>系列详情渲染目录（只列已发布）</td><td>id / title / status</td></tr>
 *   <tr><td>系列添加文章时校验存在</td><td>id</td></tr>
 * </table>
 *
 * <p>
 * ⚠️ <b>不要往这里加字段</b>。每加一个字段，就等于让所有使用方都耦合到它；
 * 真的需要更多信息时，应该新增一个语义更明确的方法（例如 {@code getArticleDetailBrief}）。
 * </p>
 */
@Data
public class ArticleBriefDTO {

    /** 文章ID */
    private Long id;

    /** 文章标题 */
    private String title;

    /** 作者ID（评论通知需要知道"该通知谁"） */
    private Long authorId;

    /** 状态：1=已发布 0=草稿（系列目录只展示已发布） */
    private Integer status;
}
