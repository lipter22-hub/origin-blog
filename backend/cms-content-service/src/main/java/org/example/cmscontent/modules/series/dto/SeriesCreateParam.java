package org.example.cmscontent.modules.series.dto;

import lombok.Data;

/**
 * 创建系列的入参
 *
 * <h3>为什么不再让 Controller 传 {@code Series} 实体</h3>
 * <p>
 * 改造前 {@code PublicSeriesController.createSeries} 签名是
 * {@code createSeries(@RequestBody Series series)}：客户端能塞进
 * {@code articleCount}、{@code sort}、{@code deleted} 等不该由它决定的字段
 * （当前靠 Service 里几行覆盖挡住，属于"靠人记得"的安全）。
 * </p>
 * <p>
 * 已核对前端（cms-web/src/views/Write/index.vue:208）：只发送
 * {@code {title, description}} 两个字段。
 * </p>
 */
@Data
public class SeriesCreateParam {

    /** 系列标题（必填） */
    private String title;

    /** 系列描述（可空） */
    private String description;

    /** 封面图URL（管理端可选填） */
    private String cover;

    /** 排序值（管理端可选填，默认 0） */
    private Integer sort;

    /** 作者ID —— 由控制器从登录态填入，不接受客户端传入 */
    private Long authorId;
}
