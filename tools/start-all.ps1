# 一键启动本地开发环境（中间件 + 6 个后端单元）
#
# 用法：
#   .\tools\start-all.ps1                 # 中间件 + 6 个服务（已在跑的跳过）
#   .\tools\start-all.ps1 -SkipMiddleware # 只起后端服务
#
# 说明：
#   · 中间件用 docker start 复用已有容器（不重建），MySQL 在宿主机、不由本脚本管理；
#   · 服务用 tools\run-*.ps1 启动（自动加载根目录 .env）；admin 监控端口沿用 18082
#     （本机 8082 被 QQ 占用，见 HANDOFF）；jvm 进程后台隐藏启动；
#   · 幂等：端口已监听的服务会跳过。
param(
    [switch]$SkipMiddleware
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$curl = "curl.exe"

function Test-Listening([int]$port) {
    return @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue).Count -gt 0
}

function Wait-Port([int]$port, [int]$timeoutSec = 120) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-Listening $port) { return $true }
        Start-Sleep -Seconds 3
    }
    return $false
}

function Wait-Health([string]$url, [int]$timeoutSec = 180) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        $code = & $curl -s -o NUL -w "%{http_code}" --max-time 5 $url 2>$null
        if ($code -eq "200") { return $true }
        Start-Sleep -Seconds 3
    }
    return $false
}

$containers = @(
    @("cms-redis", 6379, "http://localhost:6379"),
    @("cms-rabbitmq", 15672, "http://localhost:15672"),
    @("cms-elasticsearch", 9201, "http://localhost:9201"),
    @("cms-milvus-etcd", 2379, ""),
    @("cms-milvus-minio", 9000, "http://localhost:9000/minio/health/live"),
    @("cms-milvus", 19530, ""),
    @("cms-nacos", 8848, "http://localhost:8848/nacos/v3/admin/core/cluster/node/self"),
    @("cms-zipkin", 9411, "http://localhost:9411/health"),
    @("cms-prometheus", 9090, "http://localhost:9090/-/healthy"),
    @("cms-grafana", 3000, "http://localhost:3000/api/health")
)

if (-not $SkipMiddleware) {
    Write-Host "==> 中间件（docker start，已在跑的跳过）" -ForegroundColor Cyan
    foreach ($c in $containers) {
        $name = $c[0]
        $running = (& docker inspect -f '{{.State.Running}}' $name 2>$null)
        if ($running -ne 'true') {
            & docker start $name 2>&1 | Out-Null
            Write-Host ("  started  {0}" -f $name)
        } else {
            Write-Host ("  running  {0}" -f $name)
        }
    }
    # Nacos 没有 healthcheck，单独轮询 v3 健康端点
    $nacosOk = Wait-Health "http://localhost:8848/nacos/v3/admin/core/cluster/node/self" 120
    if (-not $nacosOk) { Write-Host "  ⚠️ Nacos 未就绪（8848 无 200），服务注册可能失败" -ForegroundColor Yellow }
}

$services = @(
    @{ Name = "content"; Port = 8083; Health = "http://localhost:9083/actuator/health"; Script = "run-content-service.ps1"; Extra = "" },
    @{ Name = "interaction"; Port = 8084; Health = "http://localhost:9084/actuator/health"; Script = "run-interaction-service.ps1"; Extra = "" },
    @{ Name = "user"; Port = 8086; Health = "http://localhost:9086/actuator/health"; Script = "run-user-service.ps1"; Extra = "" },
    @{ Name = "ai"; Port = 8085; Health = "http://localhost:9085/actuator/health"; Script = "run-ai-service.ps1"; Extra = "" },
    @{ Name = "gateway"; Port = 8080; Health = "http://localhost:9080/actuator/health"; Script = "run-gateway.ps1"; Extra = "" },
    @{ Name = "admin"; Port = 8081; Health = "http://localhost:18082/actuator/health"; Script = "run-backend.ps1"; Extra = "`$env:MANAGEMENT_SERVER_PORT='18082';" }
)

Write-Host ""
Write-Host "==> 后端服务" -ForegroundColor Cyan
foreach ($s in $services) {
    if (Test-Listening $s.Port) {
        Write-Host ("  running  {0,-12} :{1}" -f $s.Name, $s.Port)
        continue
    }
    $cmd = "Set-Location '$root'; $($s.Extra) & '$root\tools\$($s.Script)'"
    Start-Process powershell.exe -ArgumentList @("-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", $cmd) -WindowStyle Hidden
    Write-Host ("  starting {0,-12} :{1}" -f $s.Name, $s.Port)
}

Write-Host ""
Write-Host "==> 等待端口与健康检查" -ForegroundColor Cyan
$failed = @()
foreach ($s in $services) {
    $portOk = Wait-Port $s.Port 150
    $healthOk = if ($portOk) { Wait-Health $s.Health 180 } else { $false }
    if ($portOk) {
        Write-Host ("  {0,-12} port=UP  health={1}" -f $s.Name, $(if ($healthOk) { "200" } else { "FAIL" }))
    } else {
        Write-Host ("  {0,-12} port=DOWN" -f $s.Name) -ForegroundColor Red
    }
    if (-not $healthOk) { $failed += $s.Name }
}

Write-Host ""
& docker ps --format '  {{.Names}}  {{.Status}}' 2>$null | Where-Object { $_ -match 'cms-' } | Select-Object -First 15
Write-Host ""
if ($failed.Count -gt 0) {
    Write-Host ("[FAIL] 未健康：{0}" -f ($failed -join ", ")) -ForegroundColor Red
    exit 1
}
Write-Host "[OK] 中间件 + 6 个服务已就绪" -ForegroundColor Green
