# 源点博客系统（Spring Cloud 微服务）🚀

> 从单体内容管理系统演进为 6 个独立部署单元：网关、BFF、内容、互动、AI、用户。

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange?logo=openjdk" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring_Boot-3.5.16-brightgreen?logo=springboot" alt="Spring Boot 3.5">
  <img src="https://img.shields.io/badge/Spring_Cloud-2025.0.0-6DB33F?logo=spring" alt="Spring Cloud">
  <img src="https://img.shields.io/badge/Nacos-3.0.3-00A3E0" alt="Nacos 3">
  <img src="https://img.shields.io/badge/Services-6-blue" alt="6 services">
  <img src="https://img.shields.io/badge/Tests-172-success" alt="172 tests">
  <img src="https://img.shields.io/badge/CI-Gitee_Go-orange" alt="Gitee Go CI">
  <img src="https://img.shields.io/badge/license-MIT-green" alt="MIT">
</p>

---

## 📖 项目简介

源点博客系统是一个面向写作、发布、搜索和 AI 阅读的博客/内容平台。

项目最初是单体 CMS，后来按业务边界拆成 **6 个可独立部署的服务**、**12 个 Maven 模块**。拆分后重点处理了：

- 网关统一鉴权：外部 JWT + 内部 HMAC 请求签名
- 服务间调用：OpenFeign + Nacos 注册发现
- 数据隔离：独立 schema、独立数据库账号、表级授权
- 异步一致性：RabbitMQ + 内容域 Outbox + Relay
- 稳定性：Resilience4j 熔断降级、Nacos Config 热更新限流
- AI 能力：DashScope Embedding + Milvus + RAG 问答
- 工程化：Docker Compose、Caddy、172 个测试、Gitee Go CI

> 这是个人学习项目，重点是微服务拆分、服务治理和工程化实践，不是商业化 CMS。

---

## 🏗️ 服务架构

```mermaid
flowchart LR
    U[用户端 web<br/>:5174] --> G[API 网关<br/>:8080]
    A[管理端 admin<br/>:5173] --> G

    G -->|/public /auth /dashboard /statistics| ADM[cms-admin<br/>BFF + 鉴权]
    G -->|/article /category /tag /upload| CONTENT[cms-content-service]
    G -->|/comment /notification /ws| INTER[cms-interaction-service]
    G -->|/user /menu /dept /log| USER[cms-user-service]

    ADM -->|OpenFeign| CONTENT
    ADM -->|OpenFeign| INTER
    ADM -->|OpenFeign| USER
    ADM -->|OpenFeign| AI[cms-ai-service]

    ADM --> N[Nacos]
    CONTENT --> N
    INTER --> N
    USER --> N
    AI --> N

    ADM --> M[(MySQL)]
    CONTENT --> M
    INTER --> M
    USER --> M
    ADM --> R[(Redis)]
    CONTENT --> R
    INTER --> R
    USER --> R
    CONTENT --> MQ[(RabbitMQ)]
    INTER --> MQ
    USER --> MQ
    ADM --> ES[(Elasticsearch)]
    AI --> MV[(Milvus)]
```

### 服务清单

| 服务 | 端口（业务 / 管理） | 职责 |
|------|---------------------|------|
| `cms-gateway` | 8080 / 9080 | 唯一入口、JWT 鉴权、内部签名、路由 |
| `cms-admin` | 8081 / 18082（Docker 8082） | BFF、登录鉴权、AI 接口、仪表盘、统计 |
| `cms-content-service` | 8083 / 9083 | 文章、分类、标签、系列、页面、附件、ES |
| `cms-interaction-service` | 8084 / 9084 | 评论、关注、通知、公告、举报、WebSocket |
| `cms-ai-service` | 8085 / 9085 | 向量化、RAG、问答、相似文章 |
| `cms-user-service` | 8086 / 9086 | 用户、认证、角色、菜单、部门、日志 |

> 本地开发时 `cms-admin` 的管理端口由启动脚本设为 **18082**，避免和 QQ 等本机端口冲突；容器内为 8082。

---

## ✨ 核心设计

### 1. 网关统一鉴权

- 外部请求统一走 `cms-gateway:8080`
- JWT 负责用户身份，网关解析后向下游注入 `X-User-*`
- 服务间请求使用 **HMAC-SHA256 内部签名**，签名覆盖 method/path/query/timestamp/nonce，带 ±60s 时效和防重放
- 公开接口只是“免 JWT”，仍然强制内部验签，避免绕过网关直接攻击服务

### 2. 服务边界与数据隔离

- 一个 MySQL 实例，两个 schema：`cms_db`（用户/互动/管理）和 `cms_content`（内容）
- 四个独立数据库账号，按表授权；生产环境禁止跨服务直接读表
- 跨服务数据通过内部 API / Feign 获取
- `cms-api-contracts` 统一存放跨服务 DTO 和事件对象，避免各服务重复定义

### 3. 异步最终一致性

- RabbitMQ 解耦用户资料、评论数、关注关系等变更
- 内容域使用 **Outbox + 定时 Relay** 保证事件最终投递
- 13 个消费者维护作者快照、评论计数等读模型
- 消费失败不无限重投，避免消息风暴

### 4. 稳定性与配置

- Resilience4j 对 AI、内容读取等外部依赖做熔断和降级
- Nacos Config 管理可热更新的限流阈值、业务开关
- `@RateLimit` 支持注解默认值 + Nacos 覆盖，阈值调整后无需重启
- Redis 令牌桶限流，按 IP + 方法维度计数

### 5. AI / RAG

- 文章内容经 DashScope Embedding 写入 Milvus
- 用户提问时先做语义检索，再把相关片段交给 LLM 生成答案
- 支持相似文章、AI 摘要、AI 审核等异步任务
- 主模型 DeepSeek，失败自动切换备用模型，双失败返回友好降级文案

### 6. 工程化

- JUnit 5 + Mockito + ArchUnit，共 172 个测试
- Gitee Go 流水线：编译、单测、架构测试
- Docker Compose 本地全容器编排；服务器使用 `docker-compose.server.yml` + Caddy

---

## 📦 技术栈

| 层 | 技术 |
|------|------|
| 语言 / 框架 | Java 21、Spring Boot 3.5.16、Spring Cloud 2025.0.0、Spring Cloud Alibaba 2025.0.0.0 |
| 服务治理 | Nacos 3.0.3（注册发现 + admin 配置）、OpenFeign、Spring Cloud LoadBalancer |
| 网关 / 安全 | Spring Cloud Gateway、Spring Security、JWT、HMAC-SHA256 |
| 数据访问 | MySQL 8、MyBatis-Plus 3.5.12、Redis 7 |
| 消息 / 一致性 | RabbitMQ 3、Outbox + Relay |
| 搜索 / 向量 | Elasticsearch 7.17 + IK、Milvus 3.0-beta、DashScope Embedding |
| AI | DeepSeek Chat（OpenAI 兼容）、DashScope qwen-plus 备用 |
| 稳定性 | Resilience4j、Redis Lua 令牌桶、Nacos Config 热更新 |
| 前端 | Vue 3、Vite、Element Plus、Pinia、ECharts |
| 部署 / CI | Docker Compose、Caddy、Gitee Go、JUnit 5、Mockito、ArchUnit |

---

## 📸 界面预览

<table>
  <tr>
    <td width="50%"><b>🤖 AI 助手对话</b><br><img src="docs/screenshots/01-ai-assistant.png" alt="AI 助手"></td>
    <td width="50%"><b>📝 Markdown 写作 + AI 面板</b><br><img src="docs/screenshots/02-write-ai.png" alt="写作"></td>
  </tr>
  <tr>
    <td><b>📖 文章详情 + AI 阅读助手</b><br><img src="docs/screenshots/03-article-detail.png" alt="文章详情"></td>
    <td><b>🏠 首页文章列表</b><br><img src="docs/screenshots/04-homepage.png" alt="首页"></td>
  </tr>
  <tr>
    <td><b>📊 管理端仪表盘</b><br><img src="docs/screenshots/05-admin-dashboard.png" alt="仪表盘"></td>
    <td><b>🛡️ AI 内容审核</b><br><img src="docs/screenshots/06-admin-audit.png" alt="AI 审核"></td>
  </tr>
</table>

---

## 🎯 功能清单

### 🤖 AI 智能

- AI 助手对话：自然语言查询文章、评论、分类、标签、系列
- AI 写作工作台：标题建议、润色、扩写、缩写、语气调整、智能续写
- AI 阅读助手：解释术语、总结要点、解释代码块
- AI 摘要、AI 内容审核、AI 情感分析、AI 智能标签、AI 文章大纲
- RAG 知识库问答：基于全站文章的语义检索 + 生成
- AI 相关推荐：向量语义相似文章

### ✍️ 写作与发布

- 富文本 + Markdown 双模式编辑器
- Markdown 图片粘贴上传
- 草稿自动保存、定时发布
- 文章版本历史与回滚

### 👥 社区互动

- 评论、回复、点赞、收藏、关注
- 内容举报与处理
- WebSocket 实时通知
- 邮件异步通知
- 阅读历史

### 📰 内容组织

- 多级分类、标签、系列/专栏
- Elasticsearch 全文搜索（IK 分词）
- SEO：动态 title、meta description、Open Graph、sitemap.xml

### 🛡️ 安全与体验

- 暗色模式
- 图形验证码
- JWT + 角色权限
- IP 令牌桶限流
- XSS 防护
- 管理端：文章 / 评论 / 用户 / 分类 / 标签 / 系列 / 菜单 / 角色 / 日志 / 公告 / 页面 / 附件 / 通知 / 举报 / 仪表盘 / 统计

---

## 🚀 快速开始

### 环境要求

- JDK 21
- Maven 3.9+
- Node.js 20+
- Docker Desktop（中间件用）
- 本机 MySQL 8（默认本机 `3306`，不容器化）

### 1. 配置环境变量

```bash
cp .env.example .env
# 编辑 .env，至少填写 MySQL 密码、JWT、Nacos、内部签名密钥和 AI Key
```

### 2. 本地开发（推荐）

```powershell
# 启动中间件 + 6 个后端服务（缺谁起谁）
.\tools\start-all.ps1

# 前端分别启动
cd admin
npm install
npm run dev      # http://localhost:5173

cd ..\web
npm install
npm run dev      # http://localhost:5174

# 停止后端和中间件
.\tools\stop-all.ps1
```

也可以只启动中间件，在 IDEA 中手动运行 6 个 Spring Boot 启动类：

```powershell
.\up.ps1
```

### 3. 全容器启动

```powershell
# 先停掉本地 6 个 Java 进程和前端，避免端口冲突
.\tools\stop-all.ps1

# 构建 jar 并启动中间件 + 6 个服务 + 2 个前端
.\build.ps1
.\up.ps1 -Prod -Build

# 停止全容器栈
.\down.ps1 -Prod
```

> 服务器部署使用 `deploy/docker-compose.server.yml` 叠加生产编排，由 Caddy 暴露 80/443；需要提前准备域名、TLS、MySQL 和 `.env`。

### 4. 访问入口

| 入口 | 地址 |
|------|------|
| 用户端 | http://localhost:5174 |
| 管理端 | http://localhost:5173 |
| API 网关 | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Nacos 控制台 | http://localhost:8849 |
| RabbitMQ 管理 | http://localhost:15672 |
| Elasticsearch | http://localhost:9201 |
| Milvus | localhost:19530 |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |
| Zipkin | http://localhost:9411 |

### 5. 初始化搜索 / RAG 索引

```bash
# RAG 知识库索引（管理员 JWT）
curl -X POST http://localhost:8080/public/ai/reindex \
  -H "Authorization: Bearer <管理员 JWT>"

# ES 搜索索引
curl -X POST http://localhost:8080/public/articles/reindex-es \
  -H "Authorization: Bearer <管理员 JWT>"
```

返回 `202` 后可通过返回的 `taskId` 查询进度。

---

## 🔧 环境变量

常用变量：

| 变量 | 说明 |
|------|------|
| `JWT_SECRET` | JWT 签名密钥，至少 32 字符 |
| `INTERNAL_SIGNING_SECRET` | 服务间 HMAC 签名密钥，所有服务一致 |
| `NACOS_AUTH_TOKEN` / `NACOS_AUTH_IDENTITY_KEY` / `NACOS_AUTH_IDENTITY_VALUE` | Nacos 3 认证三件套 |
| `DEEPSEEK_API_KEY` | DeepSeek 对话模型 |
| `DASHSCOPE_API_KEY` | DashScope Embedding / 备用模型 |
| `ALIYUN_OSS_ACCESS_KEY_ID` / `ALIYUN_OSS_ACCESS_KEY_SECRET` | 阿里云 OSS |
| `Mail_send_Username` / `Mail_send_Password` | QQ 邮箱 SMTP |
| `ADMIN_DB_USERNAME` / `ADMIN_DB_PASSWORD` | admin 数据库账号 |
| `CONTENT_DB_USER` / `CONTENT_DB_PASSWORD` | 内容库账号 |
| `USER_DB_USERNAME` / `USER_DB_PASSWORD` | 用户库账号 |
| `INTERACTION_DB_USERNAME` / `INTERACTION_DB_PASSWORD` | 互动库账号 |

完整模板见 [`.env.example`](./.env.example)。`.env` 已在 `.gitignore` 中，不会提交。

---

## 📁 项目结构

```text
my_cms/
├── backend/
│   ├── pom.xml
│   ├── cms-gateway/                 # 网关：JWT、内部签名、路由
│   ├── cms-admin/                   # BFF：登录鉴权、AI 接口、仪表盘、统计
│   ├── cms-content-service/         # 内容域：文章/分类/标签/系列/页面/附件/ES
│   ├── cms-interaction-service/     # 互动域：评论/关注/通知/公告/举报/WS
│   ├── cms-ai-service/              # AI：Embedding、Milvus、RAG
│   ├── cms-user-service/            # 用户域：用户/认证/角色/菜单/部门/日志
│   ├── cms-api-contracts/           # 跨服务 DTO / 事件契约
│   ├── cms-common-core/             # 通用结果、分页、异常
│   ├── cms-common-redis/            # Redis 锁、限流、任务状态
│   ├── cms-common-web/              # Web 安全、内部签名过滤器
│   ├── cms-common-outbox/           # Outbox + Relay 公共实现
│   └── cms-integration-tests/       # 集成冒烟测试
├── admin/                           # 管理端 Vue 3 + Vite（5173）
├── web/                             # 用户端 Vue 3 + Vite（5174）
├── deploy/
│   ├── docker-compose.yml           # 中间件
│   ├── docker-compose.prod.yml      # 6 服务 + 2 前端
│   ├── docker-compose.server.yml    # 服务器覆盖层（端口收敛 + Caddy）
│   ├── edge/Caddyfile               # HTTPS / 反向代理
│   ├── monitor/                     # Prometheus / Grafana
│   └── nacos/configs/               # Nacos 配置模板
├── tools/                           # start-all / stop-all / 测试 / 运维脚本
├── build.ps1
├── up.ps1 / down.ps1
├── .env.example
└── README.md
```

---

## 🧪 测试与 CI

```powershell
cd backend
mvn -B test
```

- 172 个测试，0 失败
- 包含 admin 的 SpringBootTest 隔离、用户/互动服务单测、ArchUnit 模块边界测试
- Gitee Go 流水线：编译 → 单测 → 架构测试
- 主分支保护规则要求 PR 通过 `后端质量门禁（PR）`

---

## 📄 许可证

[MIT](./LICENSE) © 2026 Chg_Sloly
