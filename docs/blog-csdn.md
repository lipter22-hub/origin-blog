# 从零实现 RAG 知识库 + AI Function Calling：我的全栈 CMS 踩坑记录

> 一个 Spring Boot + Vue 全栈项目，接入通义千问，让 AI 能"看懂"你的文章，还能用自然语言操作后台。本文记录完整的实现过程。

---

## 一、项目背景

我写了一个全栈 CMS（内容管理系统），技术栈是 Spring Boot 3 + Vue 3 + MySQL + Redis。功能做到一半的时候，我开始想：能不能让 AI 参与进来？

具体场景有两个：

1. **读者在文章页提问**："这篇文章讲的 Docker 网络模式是什么意思？"——AI 应该基于文章原文回答，而不是凭空编造。
2. **管理员用自然语言操作后台**："帮我找最近一周发布的、标签包含 Spring Boot 的文章"——AI 应该自动调用对应的 API。

第一个问题对应 **RAG（检索增强生成）**，第二个对应 **Function Calling**。下面分别讲实现。

---

## 二、架构总览

```
用户提问
  │
  ▼
前端 (Vue 3) ──REST──► Spring Boot (8081)
                          │
                          ├─ RAG 流程:
                          │   1. DashScope Embedding 向量化问题
                          │   2. Milvus 余弦相似度检索 Top-K 文章片段
                          │   3. 拼接 Prompt → 通义千问生成回答
                          │
                          └─ Function Calling:
                              1. 用户自然语言 → 通义千问 Chat
                              2. AI 返回 tool_call → Tool Registry 查找并执行
                              3. 工具结果回传 AI → 生成最终回答
```

全栈部署用 Docker Compose 一键启动：MySQL + Redis + ES + Milvus + RabbitMQ + 后端 + 前端，7 个容器。

---

## 三、RAG 知识库问答

### 3.1 为什么用 RAG 而不是微调？

微调大模型需要大量标注数据、GPU 算力，而且模型知识有截止日期。RAG 的思路简单得多：**把文章内容向量化存起来，用户提问时检索相关片段，拼到 Prompt 里丢给 LLM**。答案是实时的、可溯源的。

### 3.2 文本向量化：DashScope Embedding

阿里云百炼平台提供了 `text-embedding-v2` 模型，调用很简单：

```java
// 构建 Embedding 请求
Map<String, Object> body = Map.of(
    "model", "text-embedding-v2",
    "input", Map.of("texts", List.of(articleContent))
);

HttpHeaders headers = new HttpHeaders();
headers.set("Authorization", "Bearer " + apiKey);
headers.setContentType(MediaType.APPLICATION_JSON);

HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
ResponseEntity<JsonNode> response = restTemplate.postForEntity(
    API_URL, request, JsonNode.class);

// 返回的 embedding 是 1536 维浮点数组
List<Double> embedding = parseEmbedding(response.getBody());
```

### 3.3 向量存储：Milvus + HNSW 索引

选 Milvus 而不是 Redis 存向量，理由是：

| 方案 | 向量检索速度 | 过滤能力 | 水平扩展 |
|------|-------------|---------|---------|
| Redis + 手动余弦相似度 | 慢（全量遍历） | 无 | 内存限制 |
| Milvus HNSW 索引 | 毫秒级 | 支持标量过滤 | 分布式 |

Milvus 创建 Collection 时指定 HNSW 索引：

```java
// 创建 Collection Schema
CollectionSchemaParam schema = CollectionSchemaParam.newBuilder()
    .addField(FieldType.newBuilder()
        .withName("content").withDataType(DataType.VarChar).withMaxLength(65535).build())
    .addField(FieldType.newBuilder()
        .withName("embedding").withDataType(DataType.FloatVector).withDimension(1536).build())
    .withPrimaryField("id")
    .withAutoID(true)
    .build();

// HNSW 索引参数
IndexParam index = IndexParam.newBuilder()
    .withFieldName("embedding")
    .withIndexType(IndexType.HNSW)
    .withMetricType(MetricType.COSINE)  // 余弦相似度
    .withExtraParam("{\"M\": 16, \"efConstruction\": 200}")
    .build();
```

### 3.4 检索 + 生成

用户提问时的完整流程：

```java
public String ask(String question) {
    // 1. 向量化用户问题
    List<Double> questionVec = embeddingService.embed(question);

    // 2. Milvus 检索：余弦相似度 Top-K
    List<String> contextChunks = milvusClient.search(
        SearchParam.newBuilder()
            .withCollectionName("cms_knowledge")
            .withVectorFieldName("embedding")
            .withFloatVectors(List.of(questionVec))
            .withTopK(5)
            .withMetricType(MetricType.COSINE)
            .build()
    );

    // 3. 拼接 Prompt
    String prompt = """
        你是一个 CMS 知识库助手。请仅根据以下文章片段回答问题。
        如果片段中没有相关信息，请如实说"没有找到相关内容"。

        【文章片段】
        %s

        【用户问题】
        %s
        """.formatted(String.join("\n---\n", contextChunks), question);

    // 4. 调用通义千问生成
    return dashScopeClient.chat(prompt);
}
```

**关键设计**：Prompt 里加了"如果没有相关信息请如实说"——这是防幻觉的核心。不然 LLM 会自己编答案。

### 3.5 踩坑

1. **向量维度不匹配**：DashScope `text-embedding-v2` 是 1536 维，`v1` 是 1024 维。Milvus Collection 创建时维度设错了就会插入失败。建议用一个常量统一管理。
2. **容器间通信**：Milvus 和 ES 在 Docker 里要通过服务名互访（`milvus-standalone:19530`），不能用 `localhost`。这个问题调了好久。
3. **文章更新后索引同步**：发布/更新文章时异步重新 Embedding 并 Upsert 到 Milvus，删除时物理删除对应向量。用 `@Async` 避免阻塞主流程。

---

## 四、AI Function Calling：自然语言操作 CMS

### 4.1 设计思路

传统的 CMS 后台：点菜单 → 填表单 → 点搜索 → 看列表。能不能让管理员直接在对话框里打字操作？

Function Calling 的原理：告诉 LLM 你有哪些"工具"可用，LLM 判断用户意图后返回 `tool_call`，你的代码执行工具并返回结果，LLM 再生成最终回复。

### 4.2 可插拔 Tool Registry

核心是一个注册中心，所有工具统一管理：

```java
/**
 * CMS 工具注册表
 * 每个工具包含：名称、描述（给 AI 看）、参数 Schema、执行函数
 */
@Component
public class CmsTools {

    private final Map<String, ToolDefinition> registry = new LinkedHashMap<>();

    @PostConstruct
    void registerAll() {
        register(ToolDefinition.builder()
            .name("searchArticles")
            .description("按关键词搜索文章，返回标题、摘要、发布时间")
            .parameters(Map.of(
                "keyword", "搜索关键词",
                "page", "页码，默认1",
                "size", "每页数量，默认5"
            ))
            .executor(params -> articleService.search(
                params.get("keyword"),
                Integer.parseInt(params.getOrDefault("page", "1")),
                Integer.parseInt(params.getOrDefault("size", "5"))
            ))
            .build());

        register(ToolDefinition.builder()
            .name("getHotArticles")
            .description("获取最近热门文章 Top 10")
            .parameters(Map.of())
            .executor(params -> articleService.getHotArticles())
            .build());

        // ... 共注册 10 种工具
        // listCategories, listTags, searchComments,
        // getArticleDetail, getSiteStats, listSeries, etc.
    }

    /** 生成给 AI 的 tools 定义（OpenAI 兼容格式） */
    public List<Map<String, Object>> toToolDefinitions() {
        return registry.values().stream()
            .map(this::toToolJson)
            .toList();
    }

    /** 执行指定工具 */
    public Object execute(String toolName, Map<String, Object> args) {
        ToolDefinition tool = registry.get(toolName);
        if (tool == null) throw new IllegalArgumentException("未知工具: " + toolName);
        return tool.getExecutor().apply(args);
    }
}
```

### 4.3 调用流程

```java
public String chat(String userMessage) {
    // 1. 构建工具定义传给 AI
    List<Map<String, Object>> tools = cmsTools.toToolDefinitions();

    // 2. 调用通义千问（Spring AI Alibaba ChatClient）
    ChatResponse response = chatClient.prompt()
        .user(userMessage)
        .system("""
            你是源点 CMS 的管理助手。你可以使用提供的工具来查询 CMS 数据。
            规则：
            1. 必须使用工具获取数据，不要编造任何数据
            2. 如果用户的问题不清楚，询问更多细节
            3. 回复简洁，用列表或表格呈现数据
            """)
        .tools(tools)
        .call()
        .chatResponse();

    // 3. 检查是否需要调用工具
    if (response.hasToolCalls()) {
        for (ToolCall call : response.getToolCalls()) {
            String toolName = call.getName();
            Map<String, Object> args = parseArgs(call.getArguments());
            Object result = cmsTools.execute(toolName, args);

            // 将工具执行结果加入对话历史
            messages.add(new AssistantMessage(response));
            messages.add(new ToolResponseMessage(call.getId(), toJson(result)));
        }

        // 4. 带着工具结果再次调用 AI 生成最终回答
        return chatClient.prompt().messages(messages).call().content();
    }

    return response.getResult().getOutput().getContent();
}
```

### 4.4 防幻觉策略

Function Calling 模式下 AI 容易犯两种错：

1. **捏造数据**：没调用工具就直接编造结果
2. **错误调用**：给工具传了不存在的参数

我的策略：

```
System Prompt 增加了严格约束：
- "你回复的每条数据都必须来自工具返回结果"
- "不允许编造任何文章标题、作者、时间"
- "如果工具调用失败，如实告知用户，不要猜测"

CmsTools 执行层做参数校验：
- 类型检查（keyword 必须是字符串）
- 范围限制（page 最小 1，size 最大 20）
- 未知参数直接忽略
```

### 4.5 前端 SSE 流式输出

AI 回复用 SSE（Server-Sent Events）流式输出，打字机效果：

```javascript
// AiAssistant.vue
async function sendMessage(text) {
  const response = await fetch('/api/public/ai/assistant/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ content: text })
  })

  const reader = response.body.getReader()
  const decoder = new TextDecoder()

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    const chunk = decoder.decode(value)
    // 逐 token 追加到消息气泡
    appendToBubble(chunk)
  }
}
```

---

## 五、Docker Compose 全栈部署

七个容器一条命令：

```yaml
# docker-compose.yml 核心服务
services:
  mysql:      # MySQL 8.0，端口 3307
  redis:      # Redis 7，端口 6479
  elasticsearch:  # ES 7.17 + IK 分词，端口 9201
  milvus:     # Milvus 3.0 向量数据库
  rabbitmq:   # RabbitMQ 3，端口 5672
  backend:    # Spring Boot 后端，端口 8081
  frontend:   # Vue 3 前端，端口 5174
```

```bash
# 启动
docker compose up -d

# 首次部署后初始化搜索索引
curl http://localhost:8081/public/ai/reindex
curl http://localhost:8081/public/articles/reindex-es
```

---

## 六、总结

| 模块 | 核心技术 | 解决的问题 |
|------|---------|-----------|
| RAG 问答 | DashScope Embedding + Milvus HNSW + 通义千问 | 基于全站文章的 AI 问答，答案可溯源 |
| Function Calling | Spring AI Alibaba + 可插拔 Tool Registry | 自然语言操作 CMS，10 种工具 |
| 全文搜索 | Elasticsearch IK 分词 | 中文分词 + 拼音匹配 |
| 部署 | Docker Compose 七容器编排 | 一键启动，环境隔离 |

### 几个心得体会

1. **RAG 的 Prompt 设计比模型选择更重要**。"只根据以下片段回答"这句话是防幻觉的关键。
2. **Function Calling 的 System Prompt 要非常强硬**，反复强调"不要编造数据"，否则 AI 会为了满足用户而捏造。
3. **向量维度是个容易被忽略的问题**。从 Embedding 模型到 Milvus Collection 到检索代码，维度必须全程一致。
4. **Docker 容器间通信用服务名，不能用 localhost**。这个问题调试了很久。

项目已开源在 Gitee，欢迎 Star：

👉 [https://gitee.com/Chg_Sloly/my-cms](https://gitee.com/Chg_Sloly/my-cms)

---

*技术栈：Spring Boot 3 + Vue 3 + MySQL + Redis + Elasticsearch + Milvus + RabbitMQ + 通义千问*
