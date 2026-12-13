# 贡献指南

欢迎为源点 CMS 做贡献！

## 开发环境

```bash
# 1. 克隆项目
git clone <你的仓库地址>
cd my_cms

# 2. 复制环境变量
cp .env.example .env
# 编辑 .env 填入真实值

# 3. 启动依赖服务
docker compose up -d mysql redis rabbitmq milvus elasticsearch

# 4. 启动后端（IDEA 运行 CmsAdminApplication）

# 5. 启动前端
cd admin && npm install && npm run dev    # 管理端 :5173
cd web   && npm install && npm run dev    # 用户端 :5174
```

## 项目结构

| 模块 | 技术栈 | 说明 |
|------|--------|------|
| `cms-admin` | Spring Boot 3.5 + MyBatis-Plus + Spring AI Alibaba | 后端 |
| `admin` | Vue 3 + Element Plus | 管理端 |
| `web` | Vue 3 + Element Plus | 用户端 |

## 代码规范

- Java 方法用 `/** */` Javadoc
- 所有数据库字段加 `COMMENT`
- DDL 变更同步更新 `init.sql` + `sqldate/sqldate.md`
- 提交信息具体描述「做了什么 + 为什么」

## AI 工具开发

在 `CmsTools.java` 中加一个 `@Tool` 方法即可给 AI 助手添加新能力：

```java
@Tool(description = "工具描述，AI 用这段文字决定何时调用")
public String myNewTool(String param) {
    // 查询逻辑
    return JSON.toJSONString(result);
}
```

无需修改任何其他文件，Spring AI 框架自动注册。

## 提交 PR

1. Fork 本仓库
2. 创建特性分支 (`git checkout -b feature/xxx`)
3. 提交改动
4. 推送到分支
5. 创建 Pull Request
