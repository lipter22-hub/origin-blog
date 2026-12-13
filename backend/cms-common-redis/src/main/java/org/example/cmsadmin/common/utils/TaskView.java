package org.example.cmsadmin.common.utils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 任务快照的"接口视图"构造工具
 *
 * <h3>为什么需要它</h3>
 * <p>
 * {@link RedisTaskStore} 里的字段全是字符串（Redis Hash 只有字符串语义），
 * 但接口要返回数字：{@code total} / {@code indexed} / {@code failed} / {@code costMs}。
 * 如果直接把 {@code Map<String,String>} 返回给前端，响应会从
 * {@code "total": 24} 变成 {@code "total": "24"} —— 对调用方是 breaking change。
 * </p>
 *
 * <h3>为什么放在公共模块</h3>
 * <p>
 * ES 重建（{@code PublicArticleController}）和 RAG 重建（{@code PublicAiController}）
 * 各写了一份一模一样的 {@code toTaskView} + {@code parseLong}（约 40 行 × 2）。
 * 这正是"公共库要有准入标准"要防的事：为了单个控制器跑通而复制工具方法，
 * 然后两份各自演化。
 * </p>
 *
 * <h3>字段规则</h3>
 * <ul>
 *   <li>{@code taskId} / {@code status}：原样透传（没有就是 null）</li>
 *   <li>{@code total} / {@code indexed} / {@code failed} / {@code costMs}：转成 long，**字段不存在就不输出**</li>
 *   <li>{@code error}：原样透传（只在失败时存在）</li>
 * </ul>
 * <p>
 * "不存在就不输出"很重要：如果统一输出 null，ES 任务会平白多出
 * {@code "failed": null}，改变既有响应形状。
 * </p>
 */
public final class TaskView {

    /**
     * 需要转成数字的字段名（顺序即输出顺序）
     */
    private static final String[] NUMERIC_FIELDS = {"total", "indexed", "failed", "costMs"};

    /**
     * 工具类不允许实例化
     */
    private TaskView() {
    }

    /**
     * 把 Redis 里的字符串字段转成接口视图
     *
     * @param raw Redis 返回的字段表（不能为 null）
     * @return 可直接被 Jackson 序列化的视图（数字字段是 Long）
     */
    public static Map<String, Object> of(Map<String, String> raw) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", raw.get("taskId"));
        view.put("status", raw.get("status"));
        for (String field : NUMERIC_FIELDS) {
            if (raw.containsKey(field)) {
                view.put(field, parseLong(raw.get(field)));
            }
        }
        if (raw.get("error") != null) {
            view.put("error", raw.get("error"));
        }
        return view;
    }

    /**
     * 字符串转 long（解析失败返回 0，不抛异常）
     *
     * @param value 字符串
     * @return 数值
     */
    public static long parseLong(String value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
