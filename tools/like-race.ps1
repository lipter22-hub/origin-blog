# 并发点赞实验：验证 toggle 模式在并发下会发生什么
# 用法: .\tools\like-race.ps1 -ArticleId 2 -Token <jwt> -Concurrency 10
param(
    [int]$ArticleId = 2,
    [string]$Token = "",
    [int]$Concurrency = 10
)

$url = "http://127.0.0.1:8081/public/articles/$ArticleId/like"

Write-Output "Target     : $url"
Write-Output "Concurrent : $Concurrency"
Write-Output "----------------------------------------"

Add-Type -AssemblyName System.Net.Http
$handler = New-Object System.Net.Http.HttpClientHandler
$handler.MaxConnectionsPerServer = 128
$client = New-Object System.Net.Http.HttpClient($handler)
$client.Timeout = [TimeSpan]::FromSeconds(30)
$client.DefaultRequestHeaders.Add("Authorization", "Bearer $Token")

$tasks = @()
for ($i = 0; $i -lt $Concurrency; $i++) {
    $req = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Post, $url)
    $req.Content = New-Object System.Net.Http.StringContent("", [System.Text.Encoding]::UTF8, "application/json")
    $tasks += $client.PostAsync($url, $req.Content)
}
try { [System.Threading.Tasks.Task]::WaitAll($tasks) } catch {}

$codes = @{}
$bodies = New-Object System.Collections.ArrayList
foreach ($t in $tasks) {
    if ($t.Status -eq [System.Threading.Tasks.TaskStatus]::RanToCompletion) {
        $code = [int]$t.Result.StatusCode
        $body = $t.Result.Content.ReadAsStringAsync().Result
        if ($codes.ContainsKey($code)) { $codes[$code]++ } else { $codes[$code] = 1 }
        if ($bodies.Count -lt 6) { $null = $bodies.Add("$code : $body") }
    } else {
        if ($codes.ContainsKey(-1)) { $codes[-1]++ } else { $codes[-1] = 1 }
        if ($bodies.Count -lt 6) { $null = $bodies.Add("-1 : " + $t.Exception.Message) }
    }
}

Write-Output "HTTP status distribution:"
$codes.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Output ("  {0} -> {1} times" -f $_.Key, $_.Value) }
Write-Output ""
Write-Output "Sample responses:"
$bodies | ForEach-Object { "  " + $_ }

$client.Dispose()
$handler.Dispose()
