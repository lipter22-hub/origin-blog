package org.example.cmsadmin.common.web;

/**
 * 网关与下游服务之间的约定 header
 *
 * <h3>为什么把这些名字集中成一个常量类</h3>
 * <p>
 * 网关写 header、下游读 header，两边字符串一旦不一致（比如 {@code X-User-Id} 写成 {@code X-UserId}），
 * 现象是"登录了但取不到用户"，非常难查。集中定义后，网关和所有服务引同一份常量。
 * </p>
 *
 * <h3>安全边界（务必理解）</h3>
 * <p>
 * 这些 header <b>只能由网关注入</b>。下游相信它们的前提是
 * <b>每个请求都带有效的内部签名</b>（{@link InternalSignature#HEADER_TS} /
 * {@link InternalSignature#HEADER_NONCE} / {@link InternalSignature#HEADER_SIGNATURE}）。
 * </p>
 * <p>
 * ⚠️ Step 0.5 起，静态 {@code X-Internal-Token} 已废弃：它在泄露后永久有效，
 * 无法防重放。签名的设计见 {@link InternalSignature}。
 * </p>
 */
public final class GatewayHeaders {

    /** 用户 ID（Long） */
    public static final String USER_ID = "X-User-Id";

    /** 登录名 */
    public static final String USER_NAME = "X-User-Name";

    /** 角色编码（admin / user） */
    public static final String USER_ROLE = "X-User-Role";

    /** 角色 ID（可选） */
    public static final String USER_ROLE_ID = "X-User-Role-Id";

    /** 头像（可选） */
    public static final String USER_AVATAR = "X-User-Avatar";

    /** 昵称（可选） */
    public static final String USER_NICKNAME = "X-User-Nickname";

    private GatewayHeaders() {
    }
}
