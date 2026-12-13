package org.example.cmsai.llm;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大模型调用客户端（阶段 5.3：主备模型降级链）。
 *
 * <p>链路：<b>DeepSeek deepseek-chat</b>（主）→ 失败时 <b>DashScope compatible-mode qwen-plus</b>（备）。
 * 两家都走 OpenAI 兼容协议，所以请求/解析代码一致，只有 url / key / model 不同。</p>
 *
 * <h3>设计取舍</h3>
 * <ul>
 *   <li><b>不做答案缓存降级</b>：故障期间把旧答案当实时答案会误导用户，且恢复后旧答案还会继续服务；
 *       两个模型都失败时返回 null，由 RagService 统一给"AI 服务繁忙"文案（更诚实）</li>
 *   <li><b>只在 primary 抛异常/空答案时切备</b>；备模型也失败才判定整体失败</li>
 *   <li>日志明确记录用了哪个模型（验收证据），主模型失败打 WARN 附带错误摘要</li>
 * </ul>
 */
@Slf4j
@Component
public class LlmChatClient {

    /** 主模型配置（DeepSeek，OpenAI 兼容） */
    @Value("${ai.chat.url}")
    private String primaryUrl;

    @Value("${ai.chat.api-key}")
    private String primaryKey;

    @Value("${ai.chat.model:deepseek-chat}")
    private String primaryModel;

    /** 是否启用备用模型 */
    @Value("${ai.chat.fallback.enabled:true}")
    private boolean fallbackEnabled;

    /** 备用模型配置（DashScope compatible-mode，OpenAI 兼容） */
    @Value("${ai.chat.fallback.url:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}")
    private String fallbackUrl;

    @Value("${ai.chat.fallback.api-key:}")
    private String fallbackKey;

    @Value("${ai.chat.fallback.model:qwen-plus}")
    private String fallbackModel;

    private final RestTemplate restTemplate;

    public LlmChatClient(RestTemplate llmRestTemplate) {
        this.restTemplate = llmRestTemplate;
    }

    /**
     * 调用大模型（主模型失败自动切备用模型）
     *
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @return 模型回答；主备都失败返回 null（由调用方给友好文案）
     */
    public String chat(String systemPrompt, String userPrompt) {
        String answer = callOnce("primary", primaryUrl, primaryKey, primaryModel, systemPrompt, userPrompt);
        if (answer != null) {
            log.debug("LLM 主模型调用成功: model={}", primaryModel);
            return answer;
        }

        log.warn("LLM 主模型失败，尝试备用模型: primaryModel={}, fallbackEnabled={}", primaryModel, fallbackEnabled);
        if (fallbackEnabled) {
            String fallbackAnswer = callOnce("fallback", fallbackUrl, fallbackKey, fallbackModel,
                    systemPrompt, userPrompt);
            if (fallbackAnswer != null) {
                log.info("LLM 备用模型调用成功: model={}", fallbackModel);
                return fallbackAnswer;
            }
            log.error("LLM 主备模型均调用失败，返回降级文案");
        }
        return null;
    }

    /**
     * 单次调用（OpenAI 兼容协议）
     *
     * @param role         日志标识（primary/fallback）
     * @param url          接口地址
     * @param key          API Key
     * @param model        模型名
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @return 回答；失败返回 null
     */
    private String callOnce(String role, String url, String key, String model,
                            String systemPrompt, String userPrompt) {
        if (url == null || url.isBlank() || key == null || key.isBlank()) {
            log.warn("LLM {} 配置不完整（url/key 为空），跳过", role);
            return null;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + key);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)
            ));
            body.put("max_tokens", 500);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> resp = restTemplate.postForEntity(url, entity, String.class);

            JSONObject result = JSON.parseObject(resp.getBody());
            if (result == null) {
                log.warn("LLM {} 返回空响应体: model={}", role, model);
                return null;
            }
            var choices = result.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                log.warn("LLM {} 响应缺少 choices: model={}, body={}", role, model, abbreviate(resp.getBody()));
                return null;
            }
            String answer = choices.getJSONObject(0).getJSONObject("message").getString("content");
            if (answer == null || answer.isBlank()) {
                log.warn("LLM {} 返回空答案: model={}", role, model);
                return null;
            }
            return answer;
        } catch (Exception e) {
            log.warn("LLM {} 调用失败: model={}, url={}, err={}", role, model, url, e.getMessage());
            return null;
        }
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }
}
