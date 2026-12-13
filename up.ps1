# 一键启动 compose 栈（在仓库根目录执行）
#
# 用法：
#   .\up.ps1             → 只启动中间件容器（开发用）
#   .\up.ps1 -Prod       → 启动中间件 + 六个后端 + 两个前端（全容器）
#   .\up.ps1 -Prod -Build → 先执行 build.ps1 产出 jar，再构建镜像并启动
#
# 5.5b：-Prod 会先做 jar 预检（缺失直接失败，过期提示 -Build），
# 启动后等待六个应用健康，再做一次网关冒烟。
#
# 注意：全容器启动前要停掉本地 6 个 Java 进程和前端，否则 8080/5173/5174 会打架。
# 只提示端口占用，不自动杀进程。

param(
    [switch]$Prod,
    [switch]$Build
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$compose = Join-Path $root "deploy\docker-compose.yml"
$prodCompose = Join-Path $root "deploy\docker-compose.prod.yml"
$envFile = Join-Path $root ".env"

if (-not (Test-Path $compose)) { Write-Host "找不到 $compose" -ForegroundColor Red; exit 1 }
if (-not (Test-Path $prodCompose)) { Write-Host "找不到 $prodCompose" -ForegroundColor Red; exit 1 }
if (-not (Test-Path $envFile)) { Write-Host "找不到 $envFile" -ForegroundColor Red; exit 1 }
if ($Build -and -not $Prod) { Write-Host "-Build 只能和 -Prod 一起使用" -ForegroundColor Red; exit 1 }

function Test-PortListening {
    param([int]$Port)
    try {
        return [bool](Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction Stop)
    } catch {
        return $false
    }
}

# -Prod：端口占用提示（只提示，不杀进程）
if ($Prod) {
    $localPorts = @(8080, 8081, 8083, 8084, 8085, 8086, 5173, 5174)
    foreach ($port in $localPorts) {
        if (Test-PortListening $port) {
            Write-Host "⚠️ 端口 $port 已被占用；全容器启动前请先执行 .\tools\stop-all.ps1 并停掉前端" -ForegroundColor Yellow
        }
    }
}

# -Prod：jar 预检 / 可选构建
$backendRoot = Join-Path $root "backend"
$appJars = @(
    @{ Name = "gateway"; Jar = "cms-gateway\target\cms-gateway-0.0.1-SNAPSHOT.jar" },
    @{ Name = "admin"; Jar = "cms-admin\target\cms-admin-0.0.1-SNAPSHOT.jar" },
    @{ Name = "content"; Jar = "cms-content-service\target\cms-content-service-0.0.1-SNAPSHOT.jar" },
    @{ Name = "interaction"; Jar = "cms-interaction-service\target\cms-interaction-service-0.0.1-SNAPSHOT.jar" },
    @{ Name = "ai"; Jar = "cms-ai-service\target\cms-ai-service-0.0.1-SNAPSHOT.jar" },
    @{ Name = "user"; Jar = "cms-user-service\target\cms-user-service-0.0.1-SNAPSHOT.jar" }
)

if ($Prod) {
    if ($Build) {
        Write-Host "== 先执行 build.ps1（需要本地 6 个 Java 进程已停止）==" -ForegroundColor Cyan
        & (Join-Path $root "build.ps1")
        if ($LASTEXITCODE -ne 0) {
            Write-Host "build.ps1 失败，exit=$LASTEXITCODE" -ForegroundColor Red
            exit $LASTEXITCODE
        }
    }

    $missing = @()
    $stale = @()
    $pom = Get-Item (Join-Path $backendRoot "pom.xml")
    foreach ($svc in $appJars) {
        $jarPath = Join-Path $backendRoot $svc.Jar
        if (-not (Test-Path $jarPath)) {
            $missing += $svc.Name
            continue
        }
        $jar = Get-Item $jarPath
        $srcDir = Join-Path $backendRoot (($svc.Jar -split '\\target\\')[0] + "\src")
        $newestSource = Get-ChildItem $srcDir -Recurse -File -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending | Select-Object -First 1
        if ($jar.LastWriteTime -lt $pom.LastWriteTime -or
            ($newestSource -and $jar.LastWriteTime -lt $newestSource.LastWriteTime)) {
            $stale += $svc.Name
        }
    }

    if ($missing.Count -gt 0) {
        Write-Host "缺少 jar: $($missing -join ', ')；先执行 .\build.ps1 或 .\up.ps1 -Prod -Build" -ForegroundColor Red
        exit 1
    }
    if ($stale.Count -gt 0) {
        Write-Host "⚠️ 以下 jar 可能过期（源码比 jar 新）: $($stale -join ', ')；建议加 -Build" -ForegroundColor Yellow
    } else {
        Write-Host "jar 预检通过（存在且不旧于源码）" -ForegroundColor Green
    }
}

$dockerArgs = @("compose", "-f", $compose)
if ($Prod) { $dockerArgs += @("-f", $prodCompose) }
$dockerArgs += @("--env-file", $envFile, "up", "-d")
if ($Prod) { $dockerArgs += "--build" }

Write-Host "docker $($dockerArgs -join ' ')" -ForegroundColor DarkGray

# ⚠️ 调原生命令前把 ErrorActionPreference 降回 Continue：
#   docker 会把进度写 stderr（"Container xxx Starting"），
#   而上面设了 Stop —— 调用方只要加一句 2>&1 重定向，stderr 就变成
#   NativeCommandError，脚本会在这一行直接退出（不执行后面的健康等待）。
$prevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
& docker @dockerArgs
$dockerExit = $LASTEXITCODE
$ErrorActionPreference = $prevEap
if ($dockerExit -ne 0) { exit $dockerExit }

# 等 compose 内的健康检查通过（ES / Milvus / 应用都带 healthcheck）
$deadline = (Get-Date).AddSeconds(240)
while ((Get-Date) -lt $deadline) {
    $lines = & docker ps --filter "label=com.docker.compose.project=my_cms" --format "{{.Status}}" 2>$null
    $total = @($lines).Count
    $pending = @($lines | Where-Object { $_ -match "health: starting|Restarting" }).Count
    $minimum = if ($Prod) { 18 } else { 10 }
    if ($total -ge $minimum -and $pending -eq 0) { break }
    Start-Sleep -Seconds 5
}

# Nacos 单独探一次 v3 健康端点（compose 现在也有 healthcheck，这里保留作跨版本兜底）
$nacosOk = $false
for ($i = 0; $i -lt 30; $i++) {
    $code = & curl.exe -s -o NUL -w "%{http_code}" --max-time 3 `
        http://localhost:8848/nacos/v3/admin/core/cluster/node/self 2>$null
    if ($code -eq "200") { $nacosOk = $true; break }
    Start-Sleep -Seconds 2
}
if (-not $nacosOk) {
    Write-Host "⚠️ Nacos 未就绪（8848 无响应），服务注册会失败" -ForegroundColor Yellow
}

# -Prod：等待六个应用真正 healthy，并做一次网关冒烟
if ($Prod) {
    $appContainers = @(
        "cms_ai_service", "cms_backend", "cms_content_service",
        "cms_interaction_service", "cms_user_service", "cms_gateway"
    )
    $appDeadline = (Get-Date).AddSeconds(240)
    $allHealthy = $false
    while ((Get-Date) -lt $appDeadline) {
        $allHealthy = $true
        foreach ($name in $appContainers) {
            $status = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $name 2>$null
            if ($status -ne "healthy") { $allHealthy = $false; break }
        }
        if ($allHealthy) { break }
        Start-Sleep -Seconds 5
    }

    if (-not $allHealthy) {
        Write-Host "⚠️ 仍有应用未 healthy：" -ForegroundColor Yellow
        foreach ($name in $appContainers) {
            $status = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $name 2>$null
            Write-Host "  $name : $status"
        }
    } else {
        $body = & curl.exe -s --max-time 5 "http://localhost:8080/public/articles?page=1&size=1" 2>$null
        if ($body -match '"code":200') {
            Write-Host "网关冒烟通过：/public/articles code=200" -ForegroundColor Green
        } else {
            Write-Host "⚠️ 网关冒烟失败（响应不是 code=200），请检查 cms_gateway / cms_backend 日志" -ForegroundColor Yellow
        }
    }
}

& docker ps --filter "label=com.docker.compose.project=my_cms" --format "  {{.Names}}`t{{.Status}}"
