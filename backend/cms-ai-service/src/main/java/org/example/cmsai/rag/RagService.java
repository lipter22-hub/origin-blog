package org.example.cmsai.rag;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.R;
import io.milvus.param.collection.*;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.index.CreateIndexParam;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.example.cmsai.llm.LlmChatClient;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * RAG 知识库问答服务（Milvus 向量数据库版）
 * <p>
 * 使用 DashScope Embedding API 将文章内容向量化，存储到 Milvus。
 * 用户提问时通过 Milvus 向量检索找到最相关文章，调用通义千问生成答案。
 * </p>
 */
@Slf4j
@Service
public class RagService {

    /**
     * 向量化服务地址（阿里百炼 DashScope）
     * <p>DeepSeek 不提供 embedding 接口，所以向量化固定走百炼；</p>
     */
    @Value("${ai.embedding.url}")
    private String embedUrl;

    /** 向量化的 API Key */
    @Value("${ai.embedding.api-key}")
    private String embedKey;

    /** 向量化模型（v1/v2 是 1536 维，与现有 Milvus 集合一致；v3 维度不同，换它会要求重建集合） */
    @Value("${ai.embedding.model:text-embedding-v1}")
    private String embedModel;

    private final StringRedisTemplate redisTemplate;
    private final RestTemplate restTemplate;
    private final LlmChatClient llmChatClient;
    private MilvusServiceClient milvusClient;

    @Value("${milvus.host:localhost}")
    private String milvusHost;

    @Value("${milvus.port:19530}")
    private int milvusPort;
    private static final String COLLECTION_NAME = "cms_articles";
    private static final int VECTOR_DIM = 1536;

    public RagService(StringRedisTemplate redisTemplate,
                      RestTemplate llmRestTemplate,
                      LlmChatClient llmChatClient) {
        this.redisTemplate = redisTemplate;
        this.restTemplate = llmRestTemplate;
        this.llmChatClient = llmChatClient;
    }

    @PostConstruct
    public void init() {
        milvusClient = new MilvusServiceClient(
                ConnectParam.newBuilder()
                        .withHost(milvusHost)
                        .withPort(milvusPort)
                        .build());

        // 检查 Collection 是否存在，不存在则创建
        R<Boolean> hasColl = milvusClient.hasCollection(
                HasCollectionParam.newBuilder()
                        .withCollectionName(COLLECTION_NAME)
                        .build());

        if (hasColl.getData() != null && !hasColl.getData()) {
            createCollection();
        } else {
            log.info("Milvus Collection 已存在: {}", COLLECTION_NAME);
        }
        log.info("Milvus 连接成功, collection={}", COLLECTION_NAME);
    }

    @PreDestroy
    public void destroy() {
        if (milvusClient != null) milvusClient.close();
    }

    /** 创建 Collection + 索引 */
    private void createCollection() {
        // 1. 创建 Collection
        milvusClient.createCollection(CreateCollectionParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withDescription("CMS 文章向量库")
                .addFieldType(FieldType.newBuilder()
                        .withName("id").withDataType(DataType.Int64)
                        .withPrimaryKey(true).withAutoID(true).build())
                .addFieldType(FieldType.newBuilder()
                        .withName("article_id").withDataType(DataType.Int64).build())
                .addFieldType(FieldType.newBuilder()
                        .withName("embedding").withDataType(DataType.FloatVector)
                        .withDimension(VECTOR_DIM).build())
                .addFieldType(FieldType.newBuilder()
                        .withName("text").withDataType(DataType.VarChar)
                        .withMaxLength(4096).build())
                .build());

        // 2. 创建向量索引（HNSW）
        milvusClient.createIndex(CreateIndexParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withFieldName("embedding")
                .withIndexType(io.milvus.param.IndexType.HNSW)
                .withMetricType(io.milvus.param.MetricType.COSINE)
                .withExtraParam("{\"M\":16,\"efConstruction\":200}")
                .build());

        // 3. 加载到内存
        milvusClient.loadCollection(LoadCollectionParam.newBuilder()
                .withCollectionName(COLLECTION_NAME).build());

        log.info("Milvus Collection 创建完成: {}", COLLECTION_NAME);
    }

    /**
     * 将文章内容向量化并存入 Milvus
     *
     * @return true 成功，false 失败
     */
    public boolean indexArticle(Long articleId, String content) {
        if (content == null || content.length() < 10) return false;
        String text = content.substring(0, Math.min(content.length(), 800));
        float[] vector = embed(text);
        if (vector == null) return false;

        // 先删旧向量
        milvusClient.delete(DeleteParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withExpr("article_id == " + articleId)
                .build());

        // 插入新向量
        List<Float> vecList = new ArrayList<>(vector.length);
        for (float v : vector) vecList.add(v);

        List<InsertParam.Field> fields = new ArrayList<>();
        fields.add(new InsertParam.Field("article_id", Collections.singletonList(articleId)));
        fields.add(new InsertParam.Field("embedding", Collections.singletonList(vecList)));
        fields.add(new InsertParam.Field("text", Collections.singletonList(text)));

        R<io.milvus.grpc.MutationResult> result = milvusClient.insert(InsertParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withFields(fields)
                .build());

        if (result.getStatus() == 0 && result.getData() != null) {
            redisTemplate.opsForValue().set("rag:article:" + articleId, text, 7, TimeUnit.DAYS);
            log.info("RAG 文章已索引 (Milvus): articleId={}, dim={}", articleId, vector.length);
            return true;
        }
        log.warn("RAG 索引失败: articleId={}, status={}, msg={}", articleId, result.getStatus(), result.getMessage());
        return false;
    }

    /**
     * RAG 问答
     */
    public String ask(String question) {
        // 1. 向量化问题
        float[] qVector = embed(question);
        if (qVector == null) return "向量化失败，请稍后重试";

        // 2. Milvus 向量检索 Top 3
        List<Long> topArticleIds = searchMilvus(qVector);
        if (topArticleIds.isEmpty()) return "知识库中还没有文章，请先发布一些文章。";

        // 3. 构建上下文
        StringBuilder context = new StringBuilder();
        for (Long articleId : topArticleIds) {
            String text = redisTemplate.opsForValue().get("rag:article:" + articleId);
            if (text != null) {
                context.append("【文章 ").append(articleId).append("】")
                        .append(text).append("\n");
            }
        }

        // 4. 调用 LLM 生成答案
        return callLlm(question, context.toString());
    }

    /** Milvus 向量检索 */
    private List<Long> searchMilvus(float[] vector) {
        try {
            // 确保 Collection 已加载
            milvusClient.loadCollection(LoadCollectionParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).build());

            List<Float> vecList = new ArrayList<>(vector.length);
            for (float v : vector) vecList.add(v);

            SearchParam param = SearchParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME)
                    .withMetricType(io.milvus.param.MetricType.COSINE)
                    .withTopK(3)
                    .withVectorFieldName("embedding")
                    .withVectors(Collections.singletonList(vecList))
                    .withParams("{\"ef\":100}")
                    .addOutField("article_id")
                    .build();

            R<SearchResults> resp = milvusClient.search(param);
            SearchResults results = resp.getData();
            List<Long> ids = new ArrayList<>();
            // 直接从 gRPC results 中提取 article_id
            if (results != null && results.getResults().getFieldsDataCount() > 0) {
                for (var fieldData : results.getResults().getFieldsDataList()) {
                    if ("article_id".equals(fieldData.getFieldName())) {
                        var scalars = fieldData.getScalars();
                        if (scalars != null) {
                            var longData = scalars.getLongData();
                            if (longData != null) {
                                for (long id : longData.getDataList()) {
                                    if (!ids.contains(id)) ids.add(id);
                                }
                            }
                        }
                    }
                }
            }
            return ids;
        } catch (Exception e) {
            log.error("Milvus 检索失败", e);
            return Collections.emptyList();
        }
    }
    private float[] embed(String text) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + embedKey);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", embedModel);
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("texts", List.of(text));
            body.put("input", input);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> resp = restTemplate.postForEntity(embedUrl, entity, String.class);

            JSONObject result = JSON.parseObject(resp.getBody());
            JSONObject output = result.getJSONObject("output");
            if (output == null) return null;
            var embeddings = output.getJSONArray("embeddings");
            if (embeddings == null || embeddings.isEmpty()) return null;
            var vec = embeddings.getJSONObject(0).getJSONArray("embedding");
            if (vec == null) return null;

            float[] vector = new float[vec.size()];
            for (int i = 0; i < vec.size(); i++) vector[i] = vec.getFloatValue(i);
            return vector;
        } catch (Exception e) {
            log.error("Embedding 调用失败", e);
            return null;
        }
    }

    /**
     * 调用大模型（阶段 5.3：主备降级链交给 {@link LlmChatClient}）
     *
     * <p>DeepSeek 主模型失败 → DashScope qwen-plus 备用；两个都失败才返回友好文案。
     * 刻意不做“缓存旧答案”降级：故障期间返回旧答案会误导用户，恢复后还会继续服务。</p>
     */
    private String callLlm(String question, String context) {
        String systemPrompt = "你是一个知识库助手。根据提供的文章内容回答用户问题。如果文章中没有相关信息，请如实说明。用中文回答，控制在 300 字以内。";
        String userPrompt = "参考文章内容：\n" + context + "\n\n问题：" + question + "\n\n请根据以上文章内容回答。";
        String answer = llmChatClient.chat(systemPrompt, userPrompt);
        return answer != null ? answer : "AI 服务繁忙，请稍后重试";
    }

    /**
     * 查找与指定文章语义相似的文章（基于 Milvus 向量检索）
     */
    public List<Long> findSimilarArticles(Long articleId) {
        String text = redisTemplate.opsForValue().get("rag:article:" + articleId);
        if (text == null || text.length() < 10) return Collections.emptyList();
        float[] vector = embed(text);
        if (vector == null) return Collections.emptyList();
        try {
            milvusClient.loadCollection(LoadCollectionParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME).build());
            List<Float> vecList = new ArrayList<>(vector.length);
            for (float v : vector) vecList.add(v);
            SearchParam param = SearchParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME)
                    .withMetricType(io.milvus.param.MetricType.COSINE)
                    .withTopK(4)
                    .withVectorFieldName("embedding")
                    .withVectors(Collections.singletonList(vecList))
                    .withParams("{\"ef\":100}")
                    .addOutField("article_id")
                    .build();
            R<SearchResults> resp = milvusClient.search(param);
            SearchResults results = resp.getData();
            List<Long> ids = new ArrayList<>();
            if (results != null) {
                for (var fd : results.getResults().getFieldsDataList()) {
                    if ("article_id".equals(fd.getFieldName()) && fd.getScalars() != null) {
                        var data = fd.getScalars().getLongData();
                        if (data != null) {
                            for (Long id : data.getDataList()) {
                                if (!id.equals(articleId) && !ids.contains(id)) ids.add(id);
                            }
                        }
                    }
                }
            }
            return ids.size() > 3 ? ids.subList(0, 3) : ids;
        } catch (Exception e) {
            log.error("相似文章检索失败", e);
            return Collections.emptyList();
        }
    }
}
