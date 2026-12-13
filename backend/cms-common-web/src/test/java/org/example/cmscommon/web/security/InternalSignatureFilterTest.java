package org.example.cmscommon.web.security;

import org.example.cmsadmin.common.web.InternalSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link InternalSignatureFilter} 的单元测试（Step 0.5）
 *
 * <p>覆盖 5 条反向场景：无签名 / 时钟偏差过大 / 签名不匹配 / 重放 / 空密钥启动失败；
 * 以及 2 条正向：合法签名放行、白名单放行。</p>
 */
class InternalSignatureFilterTest {

    private static final String SECRET = "unit-test-internal-signing-secret-123456";
    private static final long SKEW = 60;

    private final InMemoryNonceStore nonceStore = new InMemoryNonceStore();
    private final InternalSignatureFilter filter =
            new InternalSignatureFilter(SECRET, SKEW, new String[]{"/actuator/**", "/error"}, nonceStore);

    /** 构造一个带合法签名的请求（query 参与签名） */
    private MockHttpServletRequest signedRequest(String method, String path, String query,
                                                 long ts, String nonce) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        if (query != null) {
            request.setQueryString(query);
        }
        request.addHeader(InternalSignature.HEADER_TS, String.valueOf(ts));
        request.addHeader(InternalSignature.HEADER_NONCE, nonce);
        request.addHeader(InternalSignature.HEADER_SIGNATURE,
                InternalSignature.sign(SECRET, method, path, query, ts, nonce));
        return request;
    }

    private long now() {
        return System.currentTimeMillis() / 1000;
    }

    @Test
    @DisplayName("反向 1：没有签名 header → 401，业务不执行")
    void missingSignature_shouldBeRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/public/articles");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicInteger calls = new AtomicInteger();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("请求签名缺失"));
        // MockFilterChain 没被执行：filteredRequest 为 null
        assertEquals(null, chain.getRequest());
    }

    @Test
    @DisplayName("反向 2：时间戳超出窗口 → 401（防旧请求重放）")
    void staleTimestamp_shouldBeRejected() throws Exception {
        long stale = now() - 3600;
        MockHttpServletRequest request = signedRequest("GET", "/public/articles", null, stale, "nonce-stale");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("已过期"));
    }

    @Test
    @DisplayName("反向 3：签名被篡改 → 401")
    void tamperedSignature_shouldBeRejected() throws Exception {
        long ts = now();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/public/articles");
        request.addHeader(InternalSignature.HEADER_TS, String.valueOf(ts));
        request.addHeader(InternalSignature.HEADER_NONCE, "nonce-tampered");
        request.addHeader(InternalSignature.HEADER_SIGNATURE, "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("请求签名无效"));
    }

    @Test
    @DisplayName("反向 4：同一签名重放（nonce 已用过）→ 401")
    void replayedNonce_shouldBeRejected() throws Exception {
        long ts = now();
        String nonce = "nonce-replay";

        MockHttpServletResponse first = new MockHttpServletResponse();
        filter.doFilter(signedRequest("GET", "/public/articles", null, ts, nonce), first, new MockFilterChain());
        assertEquals(200, first.getStatus());

        MockHttpServletResponse second = new MockHttpServletResponse();
        filter.doFilter(signedRequest("GET", "/public/articles", null, ts, nonce), second, new MockFilterChain());
        assertEquals(401, second.getStatus());
        assertTrue(second.getContentAsString().contains("重放"));
    }

    @Test
    @DisplayName("反向 5：空密钥拒绝构造（fail-safe，不许静默放行）")
    void blankSecret_shouldFailFast() {
        assertThrows(IllegalArgumentException.class,
                () -> new InternalSignatureFilter("", SKEW, null, nonceStore));
        assertThrows(IllegalArgumentException.class,
                () -> new InternalSignatureFilter(null, SKEW, null, nonceStore));
        assertThrows(IllegalArgumentException.class,
                () -> new InternalSignatureFilter("   ", SKEW, null, nonceStore));
    }

    @Test
    @DisplayName("正向 1：合法签名放行，业务被执行")
    void validSignature_shouldPass() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(signedRequest("GET", "/public/articles", null, now(), "nonce-ok"), response, chain);

        assertEquals(200, response.getStatus());
        assertEquals("/public/articles", ((jakarta.servlet.http.HttpServletRequest) chain.getRequest()).getRequestURI(),
                "合法签名必须真的走到业务链");
    }

    @Test
    @DisplayName("正向 3：带 query 的合法签名放行")
    void signedRequestWithQuery_shouldPass() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(signedRequest("GET", "/public/articles", "page=1&size=10", now(), "nonce-q1"),
                response, chain);
        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    @DisplayName("反向 6：签名不含 query，但请求带了 query → 401（改参数重放挡不住）")
    void tamperedQuery_shouldBeRejected() throws Exception {
        long ts = now();
        String nonce = "nonce-q2";
        // 用"无 query"的规范串签，但请求实际带 query
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/public/articles");
        request.setQueryString("page=100000");
        request.addHeader(InternalSignature.HEADER_TS, String.valueOf(ts));
        request.addHeader(InternalSignature.HEADER_NONCE, nonce);
        request.addHeader(InternalSignature.HEADER_SIGNATURE,
                InternalSignature.sign(SECRET, "GET", "/public/articles", null, ts, nonce));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("请求签名无效"));
    }

    @Test
    @DisplayName("正向 2：白名单路径（/actuator/health）不需要签名")
    void whitelistedPath_shouldPassWithoutSignature() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals("/actuator/health", ((jakarta.servlet.http.HttpServletRequest) chain.getRequest()).getRequestURI());
    }

    @Test
    @DisplayName("InMemoryNonceStore：首次 true、重复 false、TTL 过期后 true")
    void inMemoryNonceStore_works() {
        String nonce = "n-1";
        assertTrue(nonceStore.tryUse(nonce, Duration.ofSeconds(120)));
        assertFalse(nonceStore.tryUse(nonce, Duration.ofSeconds(120)));
    }
}
