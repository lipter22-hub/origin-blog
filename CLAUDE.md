# 源点 CMS 项目

> 每次会话自动加载。**保持精简** —— 详细说明见 `docs/gotchas详解.md`（按需查，不要写回本文件）。

## 项目骨架

```
backend/        → Spring Boot 3 / Java 21 / Maven 多模块，终态 6 个部署单元：
  cms-gateway             :8080/9080  唯一入口（路由/鉴权/内部签名）
  cms-admin               :8081/8082  BFF + 鉴权 + AI + 仪表盘/统计（不单独起 BFF 进程；用户域/审计已迁 user-service）
  cms-content-service     :8083/9083  内容域（文章/分类/标签/系列/页面/附件/上传/ES/定时发布）
  cms-interaction-service :8084/9084  交互域（评论/关注/通知/公告/举报/读历史）★4.3 已完成
  cms-ai-service          :8085/9085  AI / RAG（独立进程）
  cms-user-service        :8086/9086  用户域（用户/认证/角色/菜单/部门/审计/日志）★4.4 已完成
admin/          → Vue 3 + Vite 7 + Element Plus / port 5173（管理端）
web/            → Vue 3 + Vite + Element Plus / port 5174（用户端）

前端 /api → proxy → http://localhost:8080（网关，自动去除前缀）

> 3G（2026-11-18）后：cms_content 是唯一内容库；cms_db 只保留交互域/用户域/
> cms_article_snapshot/outbox；cms_db 的 11 张旧内容表已删；3G 迁移 SQL 已标废弃。
> 4.4（2026-11-21）后：用户域由 user-service 独担（含 2 个审计消费者），admin 只剩 BFF/鉴权/AI/仪表盘/统计；`/user /menu /dept /log` 已切网关
> 4.6（2026-11-21）后：各服务使用独立 MySQL 账号（cms_user_svc / cms_interaction_svc / cms_admin_svc / cms_content）；跨服务读表已清零（统计/关注数走内部 API）。
```

## 硬约束 —— 动手前必看

> 每条一行的**可执行规则**。括号里是详解编号，排查时去 `docs/gotchas详解.md` 查。

**环境与启动**
1. `docker ps` 确认 Docker 在跑，再怀疑代码（**G1**）— Docker 会自己退出；`RagService.init()` 无保护（**G7**），Milvus 连不上 = 整个应用起不来
2. `mvnw`/`mvnw.cmd` 已损坏，用系统 Maven：`D:\Maven\...\apache-maven-3.9.11\bin\mvn.cmd`（**G5**）
2.1 **命令行起 Java 必须写全路径 `D:\JavaJDK\bin\java.exe`**（= Java 21）。PATH 上裸 `java` 是 **Java 8**
    （`C:\Program Files (x86)\Common Files\Oracle\Java\javapath` 排在 `D:\JavaJDK\bin` 前面），
    用它跑 `java -jar` 会报 `UnsupportedClassVersionError`（class file 65 vs 52）。`JAVA_HOME=D:\JavaJDK` 是对的，
    Maven 与 `tools\run-*.ps1` 都走全路径，**只有手敲 `java -jar` 会踩**（G36）
2.2 **2026-11-13 已改系统 PATH**：把 `D:\JavaJDK\bin` 提到系统 PATH **第 1 位**（javapath 退到第 2），
    所以**新开的终端**里裸 `java` = **21.0.9**。⚠️ 改之前启动的进程（IDE、已开的终端、dsh）仍用旧 PATH，要重开。
    **回滚材料**：`docs/环境备份/machine-path-backup-2026-11-13.txt` +
    `docs/环境备份/回滚系统PATH到2026-11-13之前.ps1`（管理员运行）。
    **排查提示**：若出现"某工具突然找不到 Java / 版本不对 / 编译失败 / 启动报错"，**先怀疑这次 PATH 改动**——
    依赖 Java 8 的老工具（`D:\JDK_8_231`）现在裸 `java` 会拿到 21。项目自身不受影响（脚本全路径 + JAVA_HOME 未变）。
2.3 **2026-11-15 起网关是唯一入口**：业务请走 `http://localhost:8080`（`/user/info`、`/public/**` 等**不加 /api**，
    前端 vite 的 rewrite 会去掉 /api）。主站默认 `CMS_SECURITY_MODE=header`（在 `.env`），
    **直连 8081 会 401**（缺内部 HMAC 签名，Step 0.5 起）——这是预期的，不是故障。直连调试时把 `.env` 的
    `CMS_SECURITY_MODE` 改成 `jwt` 再重启主站（会绕过网关，仅限本地）。

3. `.env` 不自动加载：IDEA 靠运行配置的 9 个 env，命令行靠 `tools\run-backend.ps1`，**都必须在项目根执行**（**G3**）
4. 改 `pom.xml` 后 IDEA 必须刷新 Maven，否则报 `actuate... does not exist`（**G4**）
5. `DASHSCOPE_API_KEY` 缺失 = 整个应用起不来，不只是 AI 不可用（**G6**）
6. 端口报"被占用"但 `netstat` 查不到 → 查 `netsh int ipv4 show excludedportrange protocol=tcp`，是权限被剥夺（**G2**）

6.1 **改 `.ps1` 必须保留 UTF-8 BOM**（写回用 `UTF8Encoding($true)`）。无 BOM 的中文脚本会被 Windows
    PowerShell 5.1 按 GBK 解析，**多字节字符会把注释行和下一行粘在一起** → 下一行代码被注释吞掉、
    错误行号整体偏移。已在 `up.ps1` 上踩到：`$dockerArgs = @(...)` 被上一行注释吃掉，
    结果 `docker --env-file ... up -d`（少了 `compose -f`）。现象是"参数莫名丢失 + 行号对不上"（**G37**）
6.2 **脚本里 `$ErrorActionPreference = "Stop"` 时调原生命令（docker/mvn/git）要先临时降成 `Continue`** ——
    这些工具会把进度写 stderr，调用方只要加 `2>&1`，stderr 就变成 `NativeCommandError`，
    脚本在那一行直接退出（`up.ps1` 曾因此不执行后面的健康等待）。`up.ps1`/`build.ps1`/`down.ps1` 已加保护（**G38**）

6.3 **Resilience4j 版本不要手动钉，跟 Spring Boot BOM 走**。给它写 `2.3.0` 会让 `spring-boot3=2.3.0` /
    `spring6=2.2.0` 混版（Boot BOM 强制 2.2.0），启动报
    `NoClassDefFoundError: io/github/resilience4j/spring6/fallback/RxJava3FallbackDecorator`。
    **熔断贴包装类，不贴 Feign 接口**（Feign 本身是动态代理，再叠 AOP 容易失效）（**G39**）

**容器与数据库**
7. 容器用 `docker start <已有名字>`，**不要 `docker run` 重建**；`docker ps` 只显示运行中的，先 `docker ps -a`（**G8**）
8. 命名跟随 `docker-compose.yml` 的 `container_name`，不要另起 `cms-dev-*`（**G8**）
9. MySQL 留本机：`MySQL8` 服务 / 3306 / 开机自启 —— **不要容器化、不要停它、不要改启动类型**（**G10**）
10. 中间件主机端口：Redis `6479` / ES `9201`（保留段与 cpolar 占用所致）；容器内一律标准端口（**G9**）

**代码**
11. `/public/xxx` 的 Controller 放 `modules/api/controller/`，不是 `modules/xxx/controller/`（**G26**）
12. DDL 双写：`sqldate.md`（权威）+ `init.sql`（Docker 初始化），字段必须带 `COMMENT`（**G27**）
13. toggle 类接口用 `DELETE` 受影响行数判断，**不要 `selectCount` + `insert`**（**G15**）
14. 死锁要"处理"不要"消灭"：catch `ConcurrencyFailureException` 转友好提示，不漏 500（**G15**）
15. SSE 的 `data:` 值不能含裸换行，必须按行拆分（**G22**）
16. 判空要查 DDL 的 `IS_NULLABLE`，**不要凭感觉加判空**（**G13**）
17. 重构后必须同步改测试 —— **测试红 ≠ 代码错**，先看 `verify` 是不是旧 API（**G12**）
18. 升级依赖后必须**实测功能**（含 Function Calling），不能只看"编译通过"（**G11**）
19. 不用 sed 批量改 Vue（**G16**）；注意双 `</script>`（**G17**）；`v-else-if` 要查完整条件链（**G18**）
20. 新增页面必须加**导航入口**，否则等于白做（**G19**）
21. 在 `<script setup>` 插函数后 `grep` 检查原函数有没有被拆碎（**G20**）
22. 无限滚动 composable 要显式调 `loadNextPage()` 触发首次加载（**G21**）
23. **监控走独立端口 8082**（`management.server.port`）：8081 只留业务，`SecurityConfig` 里**不许**再给 `/actuator/**` 开例外；8082 上**没有任何认证**，生产必须 `management.server.address: 127.0.0.1`（**G28**）
24. **判断成功必须看 body 的 `code`，不是 HTTP 状态码** —— 本项目业务异常也返回 HTTP 200（限流 280/300 会被算成"成功"）（**G29**）
25. **判瓶颈必须 A/B 验证**，单次采样峰值不算证据；压测前先自证"工具/链路不是瓶颈"（**G30**）
26. **不要自定义 `CacheManager`** —— 用 Boot 自动配置 + `RedisCacheConfiguration` / `RedisCacheManagerBuilderCustomizer` 两个扩展点；自定义会让 `spring.cache.redis.*`（含 `enable-statistics`、`key-prefix`）**全部静默失效**（**G31**）。⚠️ 反过来也一样：**只要提供了 `RedisCacheConfiguration` bean，yml 里的 `key-prefix` 就不生效**，必须自己 `.prefixCacheNameWith("xxx:")`（3A/3B 审查实测，内容域与主站共用 Redis，不加前缀会缓存撞车）

**工作方法**
27. 讲原理必须**先带用户读真实源码 + 跑出真实输出**，再讲设计与淘汰赛（**G23**）
28. **不要为了"规范/整齐"改用户的实际工作流**（**G24**）
29. 跑 shell 前确认工作目录（`.env` 在项目根）（**G25**）
30. 下结论前必须**读实现或跑一次** —— "警告 ≠ 故障""搜到关键词 ≠ 读懂实现"（**G14**）
31. 跨模块"精简信息"查询**必须手写 `.select(...)` 限定列** —— `selectBatchIds`/`selectById` 查全部列（实测把 `content` 正文和 `password` 密文都捞出来了）（**G32**）
32. 数 SQL 次数别用 `Com_select`（mysql 客户端连接会 +1），要开 `general_log` 看真实 SQL（**G32**）
33. 把 Mapper 换成 Service 会让**依赖成环**（Mapper 不是 bean）→ 启动报 `BeanCurrentlyInCreation`；`@Lazy` 必须加在**构造器参数**上，字段上无效（显式构造器注入时）（**G33**）
34. **重新打包三步不可并行**：停后端 → `mvn package` **前台等完成** → 再启动。打包时 jar 被占用会报 `Unable to rename`，留下 **0.5MB 瘦 jar**（正常 fat jar **~200MB**，用文件大小自检）；与启动并行还会让 JVM 读到半个 jar 直接崩（`NoClassDefFoundError: ...ThrowableProxy`）
35. RabbitMQ 消费者必须**自己 try/catch 吞掉异常**，且容器工厂设 `setDefaultRequeueRejected(false)` —— 默认 requeue=true 会让「抛异常 → 重投 → 再抛」变成风暴；消息体若跨越要切断的依赖边，必须放 `common`（放消费方包里会让环复活）（**G35**）
36. **调接口前先读 Controller 的 `@RequestMapping` + 方法注解，不要凭记忆拼路径** —— 猜错会得到 `NoResourceFoundException`（本项目包成 `{"code":500,"msg":"系统内部错误"}`），看起来像服务端 bug。已连续踩三次：版本回滚（真实为 `/public/user/articles/...`）、上传（真实为 `/upload/attachment`）
37. **用脚本改代码时，替换文本里的换行不要用单引号包裹** —— 单引号不展开反引号，写进去的就是 4 个字面字符（`r`n），会把「注释 + 换行 + 下一行代码」粘成一行；若该行以双斜杠开头，后面的代码就被静默注释掉，编译和单测都不报。已在 ES 重建任务里踩到（status 永远停在 RUNNING）。改用双引号或 [Environment]::NewLine 拼接
38. **MySQL 的 `UPDATE ... SET` 赋值从左到右求值**（后面表达式读到前面已更新的列值）。
    写"计数 +1 并按次数算退避/阈值"时，`retry_count = retry_count + 1` 必须放**最后一个**赋值；
    否则退避翻倍、阈值提前触发（已在 outbox relay 实测并写进注释）。

39. **网关/客户端重试不能"原样重发"带一次性签名的请求**（Step 2 实测）：
    内部签名含一次性 nonce，重试复用同一 nonce 会被下游判重放 → 客户端收到 401
    「请求签名已使用过」。网关 Retry 过滤器已因此移除；要重试必须每次重新签名。

40. **outbox relay 发消息用 `rabbitTemplate.send` + 显式 `Message`，不要 `convertAndSend`**（Step 2b-0 实测）：
    payload 已是 JSON 字符串，`convertAndSend` 会过各服务的 `MessageConverter` 再编码一次
    （主站 Jackson 转换器 → 带引号的字符串；默认转换器 → 原样）。共享 relay 在两个服务上
    产生两种线上格式。直接构造 `Message`：UTF-8 字节 + `content-type=application/json` + PERSISTENT。


41. **网关同一路由写多条 `- Path=` 谓词是 AND 语义**（实测把整条路由打成 404）：一个路径不可能同时匹配
    两组通配 → 整条路由永不命中。要匹配多组路径必须写成**一条 Path + 逗号分隔**：
    `- Path=/public/**,/article/**,/comment/**`。另外管理端业务路径（/article、/comment、/category 等）
    之前漏配网关路由，管理面板经网关全部 404，已补。

42. **E2E/手写 curl 带中文 query 参数必须 URL 编码**（实测）：`?reason=中文` 未编码时网关/Tomcat 直接返回
    **400 空响应**，看起来像接口坏了。用 `--data-urlencode` 或只用 ASCII 测试值。
43. **脚本用 Replace 修改配置/代码后必须校验命中数再宣布成功**：PowerShell `Replace` 没匹配到不会报错，
    这次往 yml 插对账配置就"假成功"（打印成功但文件没变）。改完立刻 `Select-String`/`git diff` 复核。


44. **查跨域 SQL 必须同时搜 `resources/mapper/*.xml`**（Step 2b-4 实测）：本项目大量 SQL 在 XML 里，
    甚至 Java 接口上的注解被注释掉、真实 SQL 全在 XML（statistics 模块就有 6 条 cms_article 只存在于 XML）。
    只 grep Java 会漏。核对面：`grep -r "cms_article" resources/mapper` + 按模块归属判断是否允许（内容域才允许）。


45. **docs/ 是 gitignored 的本地知识库，改完必须备份**：`.\tools\backup-docs.ps1` 会把 docs 打成 zip
    放到 `C:\Users\22563\my_cms_backup\`（git bundle 只含 git 跟踪文件，**不含** docs 未跟踪部分）。
    核心文档：HANDOFF / 执行计划 / 切割方案 / 风险清单 / 标准约定，丢失等于丢工程记忆。


46. **安全默认值（11.65 审查修复）**：① Jackson 缓存 JSON 的多态 typing **必须用 `BasicPolymorphicTypeValidator`
    allowlist**，禁止 `LaissezFaireSubTypeValidator`（等于放行任意类实例化）；② 内部签名密钥
    `INTERNAL_SIGNING_SECRET` 必须 **≥32 字符**，过滤器/Feign/网关启动时断言；③ 服务端 Security 链
    不要长期 `permitAll` 兜底——至少 `authenticated()`，公开路径显式放行（内容域 /public/** 在 3D 登记）。

## 后端速查

| 分类 | 要点 |
|------|------|
| RabbitMQ | `@RabbitListener` 必须显式 `containerFactory = "rabbitListenerContainerFactory"` |
| 消息体 | `implements Serializable` + `serialVersionUID` |
| 通知 type | 1=系统 2=评论回复 3=点赞 4=下架 5=禁用评论 6=删除评论 7=关注 |
| 缓存 TTL | hotArticles 30min, articleDetail 10min, categoryList 60min, topAuthors 60min, hotTags 30min（在 `RedisCacheConfig` 的 `RedisCacheManagerBuilderCustomizer` 里配，不是 yml） |
| 击穿防护 | `@Cacheable(sync = true)` |
| 当前用户 | `SecurityContextHolder → UserPrincipal → getId() / getRole()` |
| 模块开发 | entity → mapper → service → Impl → controller → DTO → VO → sqldate.md |
| 跨模块取数 | 走对方 **Service 接口**，不碰别人的 Mapper；批量用 `getXxxBriefs(ids)`，别在循环里单个查（拆服务后是 N 次 HTTP） |
| 内网调用 | 必须带一次性签名（`X-Internal-Ts/Nonce/Signature`，HMAC-SHA256；网关与 Feign 已自动签，手写 curl 直连要自己算，密钥 `INTERNAL_SIGNING_SECRET`）。详见 `docs/微服务标准约定.md` |
| 跨服务排障 | 日志格式 `[app,traceId,spanId]`；Zipkin `http://localhost:9411`（容器 `cms-zipkin`，内存存储）。网关响应式需 `spring.reactor.context-propagation: auto` 才有 MDC |
| 一键启停 | `tools\start-all.ps1` / `tools\stop-all.ps1`（中间件 docker start；6 服务按端口缺谁起谁；admin 监控 18082） |
| 熔断 | `cms.resilience.*`（程序化 CircuitBreaker；enabled=false 热切换 A/B；阈值改后需重启）；AiClient readTimeout 15s |
| AI 降级 | ai-service 主 `deepseek-chat` → 备 `qwen-plus`（DashScope compatible-mode）；双失败给友好文案、不缓存旧答案；超时 3s/15s |
| 详情聚合 | content-service 单服务聚合（作者/评论数快照列），BFF 不跨域拼装；缓存失效由内容域负责（作者改名/评论数事件均 evict） |
| 集成冒烟 | tools\it\run-integration-tests.ps1（需栈已启动；链路 gateway→BFF→content/AI；-Dcms.it.enabled=true） |
| 监控 | Actuator 在**独立端口 8082**，8081 上访问 `/actuator/**` = **403**（业务链拦的，不是 404）。Grafana `:3000`（admin/admin，folder `my-cms`）/ Prometheus `:9090`。压测用 `tools/k6-load.js` |

## 前端速查

| 分类 | 要点 |
|------|------|
| 主色 | 用户端 `#1e80ff`，管理端 `#409eff` |
| 深色模式 | `useDarkMode()` composable，CSS 变量 `var(--bg-card)` 等 |
| 无限滚动 | `useInfiniteScroll(loadFn)`，哨兵 `<div ref="sentinelRef">` |
| 登录持久化 | localStorage 存 token+user，Pinia 初始化时恢复 |
| 403/401 | 响应拦截器自动提示"登录过期"→清 token→跳 /login |

## 新模块 checklist

1. 表 → `sqldate.md` DDL + MySQL 执行
2. 后端 → entity / mapper / service / controller / DTO
3. 前端 API → `web/src/api/public.js` 或 `admin/src/api/`
4. 前端页面 → `src/views/Xxx/index.vue`
5. 前端路由 → `src/router/index.js`
6. 文档 → `docs/HANDOFF.md`（追加本节记录）+ `docs/微服务标准约定.md`（跨服务约定）

## 页面清单

**用户端 (web)**：`/` Home `/article/:id` detail `/category/:id` Category `/search` Search `/login` Login `/write` Write `/profile` Profile `/profile/:userId` UserProfile `/settings` Settings `/tag/:tagId` Tag

**管理端 (admin)**：文章管理、我的文章、分类、评论、用户、菜单、角色、日志、公告、页面、附件、通知、举报、系列管理、个人中心、仪表盘、统计、内容分析

## 代码规范

- Java 方法用 `/** */` Javadoc + `@param`/`@return`
- JS 用 `//` 或 `/** */` 说明目的
- 禁止无注释提交
- 不确定时直接向用户确认，不可猜测
- **Git 提交信息必须具体**：推送代码到 Gitee/GitHub 时，commit message 必须说清楚「做了什么 + 为什么这样做」，禁止模糊描述如"修复bug""更新代码""优化"等。如果是多个独立改动，拆成多个 commit 分别描述


47. **往 yml 插入配置前先确认顶层 key 唯一**（3D-1 踩坑）：追加第二个顶层 cms: 后 Spring Boot 直接启动失败
    "found duplicate key cms"（SnakeYAML 重复键检查）。插入后立刻用 Select-String 确认顶层块唯一（同规则 43）。


48. **纯 Mockito 单测用 `LambdaQueryWrapper`/`LambdaUpdateWrapper` 前，必须先初始化 MyBatis-Plus TableInfo**
    （3D-4 实测）：`TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), X.class)`，
    否则报 `can not find lambda cache for this entity`。**admin 全量测试此前能过是顺序依赖（假绿）**，单跑会红——
    新搬的测试类要自己 @BeforeAll 初始化，不要依赖执行顺序。


49. **手写 E2E 的身份 header（X-User-Nickname / X-User-Name / X-User-Avatar）只能传 ASCII**（3E 实测）：
    HTTP header 是 ISO-8859-1，传中文（如 `X-User-Nickname: 管理员`）会被 Tomcat 直接拒绝为 **400 Bad Request**，
    且不打印后端异常日志，看起来像接口坏了。需要中文昵称时走登录拿 JWT，或 header 用 ASCII 测试值。


50. **PowerShell 里 curl 传 JSON body 必须写临时文件 + `--data-binary @file`**（3F-1 实测）：
    内联 JSON 会被 PowerShell 原生参数解析吞掉引号，后端收到非 JSON → Jackson 报 Unexpected character，
    表现成接口 500，实际是测试脚本问题（数组内联侥幸能过，对象内联必踩）。



51. **跨服务后缓存失效必须由"缓存拥有方"自己做**（3F-4 自审）：BFF 的 @CacheEvict 只作用于本服务
    CacheManager（key 无前缀），内容域缓存 key 带 content: 前缀，BFF 驱逐不到 → 发布/下架/删除后
    面向用户的缓存仍是旧的。写接口在被调服务侧补 @CacheEvict（或消息驱动失效）。

52. **Feign 签名客户端不要用 `@FeignClient(path = "...")`**（4.4-A 实测）：Feign 自动签名拦截器按 `RequestTemplate.path()` 算 canonical path，class-level `path` 与过滤器看到的完整路径不一致 → 下游返回 401「请求签名无效」。**把完整路径写在方法注解上**（`@PostMapping("/internal/xxx/yyy")`），签名即正确；排查现象是"直连签名 curl 能过、Feign 必 401"。
