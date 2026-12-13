package org.example.cmsadmin.common.web;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 内部调用签名（Step 0.5：替换原来的静态 {@code X-Internal-Token}）
 *
 * <h3>为什么不能再用静态令牌</h3>
 * <p>
 * 静态令牌一旦泄露（日志、抓包、镜像层、聊天记录），在换密钥之前<b>永久有效</b>，
 * 而且任何人拿到它都能伪造任意身份 header。微服务之间应该用"每次请求都不同"的凭证。
 * </p>
 *
 * <h3>协议（网关签 → 下游验）</h3>
 * <pre>
 *   X-Internal-Ts        : 签名时间，epoch 秒
 *   X-Internal-Nonce     : 一次性随机串（UUID）
 *   X-Internal-Signature : Base64URL( HMAC-SHA256( secret, canonical ) )
 *
 *   canonical = METHOD + "\n" + PATH + "\n" + QUERY + "\n" + TIMESTAMP + "\n" + NONCE
 * </pre>
 *
 * <p>
 * ⚠️ <b>QUERY 必须参与签名</b>（复查补上）：只签 path 的话，攻击者拿到一个合法签名后
 * 可以改 query（例如 {@code ?page=1} → {@code ?page=100000}）在同一时间窗内重放；
 * nonce 只能挡住"原样重放"，挡不住"改参数重放"。query 用<b>原始串</b>
 * （{@code request.getQueryString()} / {@code URI.getRawQuery()}），三方按线上传输的字节计算。
 * </p>
 * <p>
 * ⚠️ <b>body 目前不参与签名</b>（已知限制）：网关是响应式流，读 body 需要缓冲整个请求体，成本高。
 * 内网目前是明文 HTTP，理论上有"改 body"风险；后续用 TLS/mTLS 或网关 body 缓存补齐，
 * 现阶段依赖"服务端口不可从外部访问 + 网络隔离"（D2 三道防线）。
 * </p>
 *
 * <h3>三道校验（缺一不可）</h3>
 * <ol>
 *   <li><b>时间窗</b>：{@code |now - ts| <= 60s}，挡住"抓一个旧请求无限重放"</li>
 *   <li><b>nonce 一次性</b>：靠 {@link NonceStore}（Redis SETNX），挡住"时间窗内重复重放"</li>
 *   <li><b>签名</b>：常量时间比较，挡住"改 method/path 后重用签名"</li>
 * </ol>
 *
 * <h3>为什么把 canonical 里带上 method 和 path</h3>
 * <p>
 * 只签时间戳的话，攻击者可以把给 {@code GET /public/articles} 的签名拿去调
 * {@code DELETE /user/1}。带上 method+path 后，签名与"这次请求做什么"绑定。
 * </p>
 *
 * <p>本类放在 {@code cms-common-core}（零 Spring 依赖），网关（WebFlux）和各服务（Servlet）共用同一份实现。</p>
 */
public final class InternalSignature {

    /** 签名时间 header（epoch 秒） */
    public static final String HEADER_TS = "X-Internal-Ts";

    /** 一次性随机串 header */
    public static final String HEADER_NONCE = "X-Internal-Nonce";

    /** HMAC-SHA256 签名 header（Base64URL，无填充） */
    public static final String HEADER_SIGNATURE = "X-Internal-Signature";

    /** 默认允许的时钟偏差（秒）：服务器之间可能有几秒误差 */
    public static final long DEFAULT_CLOCK_SKEW_SECONDS = 60;

    private static final String ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private InternalSignature() {
    }

    /**
     * 生成签名（网关侧）
     *
     * @param secret        共享密钥（≥32 字节随机串）
     * @param method        HTTP 方法（如 GET）
     * @param path          请求路径（不含 query，如 /public/articles）
     * @param timestampSec  签名时间（epoch 秒）
     * @param nonce         一次性随机串
     * @return Base64URL 签名
     */
    public static String sign(String secret, String method, String path, String query,
                              long timestampSec, String nonce) {
        String canonical = canonical(method, path, query, timestampSec, nonce);
        return ENCODER.encodeToString(hmac(secret, canonical));
    }

    /**
     * 校验签名（下游侧，只做"签名对不对"，时间窗/nonce 由调用方另外校验）
     *
     * @param secret    共享密钥
     * @param method    HTTP 方法
     * @param path      请求路径
     * @param timestampSec 签名时间
     * @param nonce     一次性随机串
     * @param signature 待校验签名
     * @return 是否匹配
     */
    public static boolean verify(String secret, String method, String path, String query,
                                 long timestampSec, String nonce, String signature) {
        if (signature == null || signature.isEmpty()) {
            return false;
        }
        String expected = sign(secret, method, path, query, timestampSec, nonce);
        // 常量时间比较：避免按字节短路泄露"前缀猜对了几个字符"
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 时间窗校验
     *
     * @param timestampSec 请求里的签名时间（epoch 秒）
     * @param nowSec       当前时间（epoch 秒）
     * @param skewSeconds  允许偏差（秒）
     * @return 是否在窗口内
     */
    public static boolean isFresh(long timestampSec, long nowSec, long skewSeconds) {
        return Math.abs(nowSec - timestampSec) <= skewSeconds;
    }

    /**
     * 拼出被签名的规范串（网关与下游必须完全一致，这里集中定义避免两边各写一份）
     *
     * @param method       HTTP 方法
     * @param path         请求路径
     * @param timestampSec 签名时间
     * @param nonce        一次性随机串
     * @return 规范串
     */
    public static String canonical(String method, String path, String query,
                                   long timestampSec, String nonce) {
        return method + "\n" + path + "\n" + (query == null ? "" : query)
                + "\n" + timestampSec + "\n" + nonce;
    }

    /**
     * 解出 Base64URL 签名原文（测试用）
     *
     * @param signature 签名串
     * @return 原始字节
     */
    static byte[] decode(String signature) {
        return DECODER.decode(signature);
    }

    private static byte[] hmac(String secret, String canonical) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            // 算法/密钥是 JDK 内置能力，走到这里说明密钥非法（例如空串）
            throw new IllegalStateException("内部签名计算失败: " + e.getMessage(), e);
        }
    }
}
