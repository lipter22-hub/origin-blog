# 一键停止本地开发环境
#
# 用法：
#   .\tools\stop-all.ps1              # 只停 6 个后端服务（中间件继续跑）
#   .\tools\stop-all.ps1 -Middleware  # 同时停中间件容器（MySQL 在宿主机，不受影响）
#
# 说明：
#   · 按端口找监听进程并 Stop-Process（不用杀所有 java，避免误杀 IDEA/其它项目）；
#   · 中间件顺序：Milvus → 依赖容器 → Redis/Rabbit/ES/Nacos/Zipkin；
#   · 可配合 start-all.ps1 做全容器测试前后恢复本地环境。
param(
    [switch]$Middleware
)

$ErrorActionPreference = "Stop"

$ports = @(
    @(8080, "gateway"),
    @(8081, "admin"),
    @(8083, "content"),
    @(8084, "interaction"),
    @(8085, "ai"),
    @(8086, "user")
)

Write-Host "==> 停止后端服务" -ForegroundColor Cyan
foreach ($p in $ports) {
    $port = [int]$p[0]
    $name = [string]$p[1]
    $conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) {
        $procId = $conn.OwningProcess
        try {
            Stop-Process -Id $procId -Force -ErrorAction Stop
            Write-Host ("  stopped  {0,-12} :{1}  PID {2}" -f $name, $port, $procId)
        } catch {
            Write-Host ("  ⚠️ 停止失败 {0} PID {1}: {2}" -f $name, $procId, $_.Exception.Message) -ForegroundColor Yellow
        }
    } else {
        Write-Host ("  down     {0,-12} :{1}" -f $name, $port)
    }
}

# 等端口释放
$deadline = (Get-Date).AddSeconds(30)
while ((Get-Date) -lt $deadline) {
    $left = @($ports | Where-Object { @(Get-NetTCPConnection -LocalPort ([int]$_[0]) -State Listen -ErrorAction SilentlyContinue).Count -gt 0 })
    if ($left.Count -eq 0) { break }
    Start-Sleep -Seconds 1
}

if ($Middleware) {
    Write-Host ""
    Write-Host "==> 停止中间件容器（MySQL 在宿主机，不动）" -ForegroundColor Cyan
    $containers = @('cms-milvus', 'cms-milvus-minio', 'cms-milvus-etcd', 'cms-elasticsearch',
        'cms-rabbitmq', 'cms-redis', 'cms-zipkin', 'cms-nacos', 'cms-prometheus', 'cms-grafana')
    foreach ($c in $containers) {
        $running = (& docker inspect -f '{{.State.Running}}' $c 2>$null)
        if ($running -eq 'true') {
            & docker stop $c 2>&1 | Out-Null
            Write-Host ("  stopped  " + $c)
        } else {
            Write-Host ("  down     " + $c)
        }
    }
}

Write-Host ""
Write-Host "[OK] 停止完成" -ForegroundColor Green
