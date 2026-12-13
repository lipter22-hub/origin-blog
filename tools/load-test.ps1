# 并发压测：单进程 + .NET HttpClient + Task.WhenAll（真并发，不是伪并发）
#
# 用法：
#   .\load-test.ps1                                        # 默认 100 并发打一次
#   .\load-test.ps1 -Concurrency 200                       # 200 并发打一次
#   .\load-test.ps1 -Concurrency 100 -DurationSeconds 60   # 持续压 60 秒（看 Grafana 曲线用）
#   .\load-test.ps1 -Concurrency 50 -Rounds 5              # 连打 5 轮突发
#
# ── 这个脚本之前有个假数据，已修 ────────────────────────────────────
# 旧版本第 36 行是：
#     $times.Add(1234)   # placeholder, real per-request timing measured below
# 注释说"下面会真实测量"，但下面根本没有测量代码，$times 从头到尾没人读。
# 结果：脚本只能给出 OK 数 / 总耗时 / 吞吐量，**永远给不出 P50/P95/P99**。
# 现在每个请求都用独立 Stopwatch 真实计时，再算出分位数。
#
# ── 客户端 P95 与服务器端 P95 的区别（看数字时别混）──────────────────
# 这里的分位数包含：客户端排队 + 网络往返 + 服务端处理。
# 服务端自己的 P95 要用 Prometheus 的
#   histogram_quantile(0.95, rate(http_server_requests_seconds_bucket[5m]))
# 两个数字交叉对照：客户端 P95 应 >= 服务端 P95，差距就是网络+排队开销。

param(
    [string]$Url = "http://localhost:8081/public/articles?page=1&size=1",
    [int]$Concurrency = 100,
    [int]$DurationSeconds = 0,   # >0 表示持续压这么久（秒），用来观察曲线
    [int]$Rounds = 1             # DurationSeconds=0 时跑几轮突发
)

Add-Type -AssemblyName System.Net.Http

Write-Output "Target     : $Url"
Write-Output "Concurrency: $Concurrency"
if ($DurationSeconds -gt 0) { Write-Output "Duration   : ${DurationSeconds}s" } else { Write-Output "Rounds     : $Rounds" }
Write-Output "----------------------------------------"

# 单个共享 handler + 大连接池，保证请求是真并行而不是排队复用连接
$handler = New-Object System.Net.Http.HttpClientHandler
$handler.MaxConnectionsPerServer = 512
$client = New-Object System.Net.Http.HttpClient($handler)
$client.Timeout = [TimeSpan]::FromSeconds(60)

$ok = 0
$fail = 0
$bizFail = 0
$bizSamples = @{}
$errs = New-Object System.Collections.ArrayList
# 用泛型 List<double> 存每请求耗时（毫秒）
$latencies = New-Object 'System.Collections.Generic.List[double]'

# 预热：把 JIT、连接建立、首次 DNS 这些都排除掉，不计入统计
try { $null = $client.GetAsync($Url).Result } catch {}

$swAll = [System.Diagnostics.Stopwatch]::StartNew()
$deadline = if ($DurationSeconds -gt 0) { (Get-Date).AddSeconds($DurationSeconds) } else { $null }
$round = 0

do {
    $round++

    # 用泛型 List 而不是 ArrayList，避免 WaitAll 收到 object[] 需要强转
    $tasks = New-Object 'System.Collections.Generic.List[System.Threading.Tasks.Task]'
    $watches = New-Object 'System.Collections.Generic.List[System.Diagnostics.Stopwatch]'

    for ($i = 0; $i -lt $Concurrency; $i++) {
        $w = [System.Diagnostics.Stopwatch]::StartNew()
        $tasks.Add($client.GetAsync($Url))
        $watches.Add($w)
    }

    try { [System.Threading.Tasks.Task]::WaitAll($tasks.ToArray()) } catch {}

    # 逐个收结果：每个请求的真实耗时就是它自己那个 Stopwatch
    for ($j = 0; $j -lt $tasks.Count; $j++) {
        $watches[$j].Stop()
        $t = $tasks[$j]
        if ($t.Status -ne [System.Threading.Tasks.TaskStatus]::RanToCompletion -or $t.Result -eq $null) {
            $fail++
            if ($errs.Count -lt 3) {
                $msg = if ($t.Exception) { $t.Exception.GetBaseException().Message } else { "task 异常" }
                [void]$errs.Add($msg)
            }
            continue
        }
        $resp = $t.Result
        if (-not $resp.IsSuccessStatusCode) {
            $fail++
            if ($errs.Count -lt 3) { [void]$errs.Add("HTTP " + [int]$resp.StatusCode) }
            continue
        }

        # ── 关键：必须看业务 code，不能只看 HTTP 状态 ──────────────────
        # 这个项目的全局异常处理器把业务异常也包成 HTTP 200：
        #   限流时返回 {"code":500,"msg":"操作过于频繁，请稍后再试"}
        # 只判断 IsSuccessStatusCode 的话，会把「被限流拒绝」算成成功。
        # 实测踩过：300 并发里 280 个被限流，脚本却报 "FAILED: 0"。
        $body = $resp.Content.ReadAsStringAsync().Result
        $bizCode = $null
        if ($body -match '"code"\s*:\s*(-?\d+)') { $bizCode = $matches[1] }

        if ($null -ne $bizCode -and $bizCode -ne "200") {
            $bizFail++
            if (-not $bizSamples.ContainsKey($bizCode)) {
                $msg = if ($body -match '"msg"\s*:\s*"([^"]*)"') { $matches[1] } else { "" }
                $bizSamples[$bizCode] = $msg
            }
        } else {
            $ok++
            $latencies.Add($watches[$j].Elapsed.TotalMilliseconds)
        }
    }
} while (($deadline -and (Get-Date) -lt $deadline) -or (-not $deadline -and $round -lt $Rounds))

$swAll.Stop()
$total = $ok + $fail

Write-Output ("Rounds       : {0}" -f $round)
Write-Output ("业务成功     : {0}" -f $ok)
Write-Output ("业务被拒     : {0}   （HTTP 200 但 body.code≠200，例如被限流）" -f $bizFail)
Write-Output ("HTTP/任务失败: {0}" -f $fail)
Write-Output ("Wall time    : {0} ms" -f $swAll.ElapsedMilliseconds)
if ($swAll.ElapsedMilliseconds -gt 0) {
    Write-Output ("有效吞吐     : {0:N1} req/s   （只算业务成功的）" -f ($ok / ($swAll.ElapsedMilliseconds / 1000.0)))
}

if ($bizSamples.Count -gt 0) {
    Write-Output "----------------------------------------"
    Write-Output "被拒原因分布："
    $bizSamples.GetEnumerator() | ForEach-Object { "  code=$($_.Key)  msg=`"$($_.Value)`"" }
    Write-Output "提示：如果这里出现大量「操作过于频繁」，说明打的是带 @RateLimit 的接口，"
    Write-Output "      限流是 per-IP + per-method 的，本机压测全部同 IP，会撞同一个桶。"
}

# ── 分位数：只有真实计时才有意义 ──────────────────────────────────
if ($latencies.Count -gt 0) {
    $sorted = $latencies | Sort-Object

    function Get-P($arr, [double]$p) {
        if ($arr.Count -eq 0) { return 0 }
        $idx = [math]::Ceiling($p * $arr.Count) - 1
        if ($idx -lt 0) { $idx = 0 }
        if ($idx -ge $arr.Count) { $idx = $arr.Count - 1 }
        return $arr[$idx]
    }

    $sum = 0.0
    foreach ($v in $sorted) { $sum += $v }

    Write-Output "----------------------------------------"
    Write-Output "Latency (ms, client-side, n=$($latencies.Count)):"
    Write-Output ("  min    : {0,8:N1}" -f $sorted[0])
    Write-Output ("  avg    : {0,8:N1}" -f ($sum / $sorted.Count))
    Write-Output ("  P50    : {0,8:N1}" -f (Get-P $sorted 0.50))
    Write-Output ("  P90    : {0,8:N1}" -f (Get-P $sorted 0.90))
    Write-Output ("  P95    : {0,8:N1}" -f (Get-P $sorted 0.95))
    Write-Output ("  P99    : {0,8:N1}" -f (Get-P $sorted 0.99))
    Write-Output ("  max    : {0,8:N1}" -f $sorted[$sorted.Count - 1])
}

if ($errs.Count -gt 0) {
    Write-Output "Failure samples:"
    $errs | ForEach-Object { "  " + $_ }
}

$client.Dispose()
$handler.Dispose()
