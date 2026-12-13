package org.example.cmsadmin.common.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link InternalSignature} 的单元测试（Step 0.5）
 *
 * <p>这里钉死"签名协议"的契约：网关和下游各写一份实现时，任何一边改了 canonical 拼接方式都会红。</p>
 */
class InternalSignatureTest {

    private static final String SECRET = "unit-test-internal-signing-secret-123456";
    private static final String OTHER_SECRET = "another-secret-abcdefghijklmnopqrstuv";

    @Test
    @DisplayName("同样的输入产生同样的签名（网关与下游一致的前提）")
    void sign_isDeterministic() {
        String a = InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1&size=10", 1794733000L, "nonce-1");
        String b = InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1&size=10", 1794733000L, "nonce-1");
        assertEquals(a, b);
        assertFalse(a.isEmpty());
    }

    @Test
    @DisplayName("canonical 串包含 method / path / 时间戳 / nonce（防换方法、换路径重放）")
    void canonical_containsAllParts() {
        String canonical = InternalSignature.canonical("GET", "/public/articles", "page=1", 1794733000L, "nonce-1");
        assertTrue(canonical.contains("GET"));
        assertTrue(canonical.contains("/public/articles"));
        assertTrue(canonical.contains("1794733000"));
        assertTrue(canonical.contains("nonce-1"));
        assertTrue(canonical.contains("page=1"), "query 必须进 canonical，否则改参数重放挡不住");
    }

    @Test
    @DisplayName("改任何一个字段签名都会变（method / path / ts / nonce / secret）")
    void sign_changesWhenAnyInputChanges() {
        String base = InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1");
        assertNotEquals(base, InternalSignature.sign(SECRET, "POST", "/public/articles", "page=1", 1794733000L, "nonce-1"));
        assertNotEquals(base, InternalSignature.sign(SECRET, "GET", "/user/page", "page=1", 1794733000L, "nonce-1"));
        assertNotEquals(base, InternalSignature.sign(SECRET, "GET", "/public/articles", "page=2", 1794733000L, "nonce-1"), "改 query 必须变签名");
        assertNotEquals(base, InternalSignature.sign(SECRET, "GET", "/public/articles", "", 1794733000L, "nonce-1"));
        assertNotEquals(base, InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1", 1794733001L, "nonce-1"));
        assertNotEquals(base, InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-2"));
        assertNotEquals(base, InternalSignature.sign(OTHER_SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1"));
    }

    @Test
    @DisplayName("verify：正确签名通过，错误签名/空签名拒绝")
    void verify_works() {
        String signature = InternalSignature.sign(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1");
        assertTrue(InternalSignature.verify(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1", signature));
        assertFalse(InternalSignature.verify(SECRET, "GET", "/user/page", "page=1", 1794733000L, "nonce-1", signature));
        assertFalse(InternalSignature.verify(SECRET, "GET", "/public/articles", "page=2", 1794733000L, "nonce-1", signature), "改 query 必须验签失败");
        assertFalse(InternalSignature.verify(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1", null));
        assertFalse(InternalSignature.verify(SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1", ""));
        assertFalse(InternalSignature.verify(OTHER_SECRET, "GET", "/public/articles", "page=1", 1794733000L, "nonce-1", signature));
    }

    @Test
    @DisplayName("时间窗：±skew 之内通过，超出拒绝")
    void isFresh_works() {
        long now = 1_794_733_000L;
        assertTrue(InternalSignature.isFresh(now, now, 60));
        assertTrue(InternalSignature.isFresh(now - 60, now, 60));
        assertTrue(InternalSignature.isFresh(now + 60, now, 60));
        assertFalse(InternalSignature.isFresh(now - 61, now, 60));
        assertFalse(InternalSignature.isFresh(now + 61, now, 60));
    }
}
