package org.example.cmsit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * 集成测试支撑类（阶段 4.7）。
 *
 * <p>只通过网关访问真实运行的服务；不启动 Spring 上下文，避免"测试里模拟一切"。
 * 地址由 {@code -Dcms.it.baseUrl} 控制，默认本机网关 {@code http://localhost:8080}。</p>
 */
final class IntegrationTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    static final String BASE_URL = System.getProperty("cms.it.baseUrl", "http://localhost:8080");

    private IntegrationTestSupport() {
    }

    /**
     * GET 并解析 JSON
     *
     * @param path 网关路径（以 / 开头）
     * @return JSON 根节点
     * @throws Exception 请求失败
     */
    static JsonNode getJson(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(60))
                .GET()
                .build();
        return send(request);
    }

    /**
     * POST JSON 并解析 JSON
     *
     * @param path 网关路径
     * @param body 请求体
     * @return JSON 根节点
     * @throws Exception 请求失败
     */
    static JsonNode postJson(String path, Map<String, ?> body) throws Exception {
        String payload = JSON.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(150))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        return send(request);
    }

    private static JsonNode send(HttpRequest request) throws Exception {
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new AssertionError("HTTP " + response.statusCode() + " " + request.uri()
                    + " body=" + abbreviate(response.body()));
        }
        return JSON.readTree(response.body());
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 300 ? text : text.substring(0, 300) + "...";
    }
}
