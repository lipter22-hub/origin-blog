# tools/ —— 本地调试与压测脚本

## load-test.ps1

并发压测脚本，用 .NET `HttpClient` + `Task.WhenAll` 在**单进程内**发真并发请求。

### 用法

```powershell
# 默认：100 并发打文章列表
.\tools\load-test.ps1

# 指定目标与并发数
.\tools\load-test.ps1 -Url "http://localhost:8081/public/articles?page=1&size=1" -Concurrency 150
.\tools\load-test.ps1 -Url "http://localhost:8081/public/ai/reindex" -Concurrency 20
```

### 输出

```
OK        : 150   FAILED: 0
Wall time : 300 ms
Throughput: 500.0 req/s
```

### ⚠️ 为什么不用 PowerShell 的 Start-Job

最初版本用的是 `Start-Job`，结果只有 8.4 req/s —— 因为**每个 job 都要启动一个
独立的 PowerShell 进程**，100 个 job 的启动开销本身就串行化了，
量到的是"启动 100 个进程有多慢"，**不是后端的并发能力**。
换成 .NET `HttpClient`（单进程 + `Task.WhenAll` + `MaxConnectionsPerServer=512`）
之后才是真实数字（657 req/s）。

**这个坑值得记住：压测工具的瓶颈常常比被测服务先到。**

### 已知限制

1. **会被 `@RateLimit` 干扰**
   项目里很多接口都带限流。例如 `/public/articles` 是 60 次/分钟，
   150 个并发打过去时，超出部分的请求会被 Bucket4j 拦掉（返回失败），
   于是"失败数"里混了**限流拒绝**和**真实错误**两种原因。
   要区分的话去看后端日志里的 `请求被限流: ... method=xxx`。
   想压测纯性能，需要先临时调大注解上的 capacity 或重启后端重置令牌桶。

2. **这是客户端视角的数字**
   只能拿到成功率、墙钟时间、吞吐量。
   想看服务端的**线程池占用**，要去日志里统计 `[nio-8081-exec-N]` 的不同编号个数，
   或者接 Actuator 看 `tomcat_threads_busy`。

3. **Windows + PowerShell 5.1 编码坑**
   脚本内容如果是 UTF-8 中文，PowerShell 5.1 会按 GBK 解析导致语法错误。
   所以这个脚本**刻意全用 ASCII**。要在脚本里写中文，得存成 UTF-8 with BOM。

### 怎么统计服务端用了多少线程

```powershell
$ids = Get-Content docs\startup.log |
  Select-String -Pattern "\[io-8081-exec-(\d+)\]" -AllMatches |
  ForEach-Object { $_.Matches } |
  ForEach-Object { [int]$_.Groups[1].Value } |
  Sort-Object -Unique
$ids.Count
```

注意：**必须等压测结束、日志写完再统计**。日志正在写入时读取会只读到一部分
（我犯过这个错，把 58 个线程误报成 6 个）。

## backup-docs.ps1 — 备份本地知识库

`docs/` 是 gitignored 的内部文档（HANDOFF / 执行计划 / 切割方案 / 风险清单 / 标准约定），
git bundle **不包含**未跟踪文件。改完文档后执行：

```powershell
.\tools\backup-docs.ps1
```

会把 docs + `.env.example` 打成 `C:\Users\<user>\my_cms_backup\docs_yyyyMMdd_HHmm.zip`，保留最近 30 份。
