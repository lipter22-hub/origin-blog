package org.example.cmsadmin.common.result;

import lombok.Data;

import java.util.Collections;
import java.util.List;

/**
 * 分页结果（替代 MyBatis-Plus 的 {@code IPage} 作为对外契约）
 *
 * <h3>为什么不用 IPage</h3>
 * <p>
 * {@code IPage} 是持久层对象，除了 {@code records} / {@code total} 之外还带着
 * {@code optimizeCountSql}、{@code searchCount}、{@code maxLimit}、{@code countId}
 * 这些"怎么查"的开关。把它们序列化给前端没有意义，拆服务后 Feign 也表达不出来，
 * 而且会让契约模块被迫依赖 MyBatis-Plus。
 * </p>
 *
 * <h3>字段是按前端实际用途定的（已核对两个前端）</h3>
 * <ul>
 *   <li>{@code records} —— 22 处 {@code res.data.records}</li>
 *   <li>{@code total} —— 14 处 {@code res.data.total}</li>
 *   <li>{@code pages} —— 5 处 {@code res.data.pages}</li>
 * </ul>
 * <p>
 * {@code pageNum} / {@code pageSize} 前端没用到，但保留（便于日志和调参时对照），
 * 序列化出来是 {@code pageNum} / {@code pageSize}，与 IPage 的 {@code current} / {@code size}
 * 字段名不同 —— 前端没有引用这两个字段，所以不影响。
 * </p>
 */
@Data
public class PageResult<T> {

    /** 当前页数据 */
    private List<T> records;

    /** 总条数 */
    private long total;

    /** 总页数 */
    private long pages;

    /** 当前页码（从 1 开始） */
    private long pageNum;

    /** 每页条数 */
    private long pageSize;

    /** 空结果（避免调用方到处判 null） */
    public static <T> PageResult<T> empty(long pageNum, long pageSize) {
        PageResult<T> r = new PageResult<>();
        r.setRecords(Collections.emptyList());
        r.setTotal(0);
        r.setPages(0);
        r.setPageNum(pageNum);
        r.setPageSize(pageSize);
        return r;
    }

    /**
     * 用"已经在手上的数据"构造分页结果
     *
     * <p>注意：故意不接收 {@code IPage}，否则 common 模块就要依赖 MyBatis-Plus。
     * 转换由各模块自己写：{@code PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize())}</p>
     *
     * @param records  当前页数据
     * @param total    总条数
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     * @param <T>      元素类型
     * @return 分页结果
     */
    public static <T> PageResult<T> of(List<T> records, long total, long pageNum, long pageSize) {
        PageResult<T> r = new PageResult<>();
        r.setRecords(records != null ? records : Collections.emptyList());
        r.setTotal(total);
        r.setPageSize(pageSize > 0 ? pageSize : 10);
        r.setPageNum(pageNum > 0 ? pageNum : 1);
        r.setPages(r.getPageSize() > 0
                ? (long) Math.ceil((double) total / r.getPageSize())
                : 0);
        return r;
    }
}
