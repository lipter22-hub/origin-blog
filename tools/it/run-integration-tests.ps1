# 4.7 集成冒烟测试：需要真实栈已启动（gateway + 5 个服务）
#
# 用法：
#   .\tools\it\run-integration-tests.ps1
#   .\tools\it\run-integration-tests.ps1 -BaseUrl http://localhost:8080
#
# 链路：
#   1) gateway → admin BFF → content-service（公开文章列表）
#   2) gateway → admin BFF → ai-service（AI 问答，真实模型调用）
param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$envFile = Join-Path $root ".env"
$mvn = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (-not $mvn) { $mvn = "D:\Maven\apache-maven-3.9.11-bin\apache-maven-3.9.11\bin\mvn.cmd" }

if (-not (Test-Path $envFile)) { Write-Error "找不到 .env：$envFile"; exit 1 }
if (-not (Test-Path $mvn)) { Write-Error "找不到 Maven：$mvn（按 CLAUDE 规则 2 使用系统 Maven）"; exit 1 }

Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim(), "Process")
    }
}

Write-Host "==> 检查栈健康（网关 + 5 个服务）" -ForegroundColor Cyan
$health = @(
    @('gateway', 'http://localhost:9080/actuator/health'),
    @('admin', 'http://localhost:18082/actuator/health', 'http://localhost:8082/actuator/health'),
    @('content', 'http://localhost:9083/actuator/health'),
    @('interaction', 'http://localhost:9084/actuator/health'),
    @('ai', 'http://localhost:9085/actuator/health'),
    @('user', 'http://localhost:9086/actuator/health')
)
$down = @()
foreach ($h in $health) {
    $code = '000'
    for ($i = 1; $i -lt $h.Count; $i++) {
        $code = & curl.exe -s -o NUL -w '%{http_code}' --max-time 10 $h[$i]
        if ($code -eq '200') { break }
    }
    Write-Host ("  {0,-12} {1}" -f $h[0], $code)
    if ($code -ne '200') { $down += $h[0] }
}
if ($down.Count -gt 0) {
    Write-Error ("栈未就绪，缺少：" + ($down -join ', ') + "；请先启动全部服务（或先用 E2E 脚本起栈）")
    exit 1
}

Write-Host ""
Write-Host "==> 运行集成冒烟（cms-integration-tests）" -ForegroundColor Cyan
$mvnArgs = @('-B', '-o', '-f', (Join-Path $root 'backend\pom.xml'), '-pl', 'cms-integration-tests',
    'test', ('-Dcms.it.enabled=true'), ('-Dcms.it.baseUrl=' + $BaseUrl))
$out = & $mvn @mvnArgs 2>&1
$code = $LASTEXITCODE
if ($code -ne 0) {
    # 首次运行离线可能缺测试依赖，退化为在线解析（CI 环境同理）
    Write-Host "  （离线失败，重试在线解析依赖）" -ForegroundColor Yellow
    $mvnArgs = @($mvnArgs | Where-Object { $_ -ne '-o' })
    $out = & $mvn @mvnArgs 2>&1
    $code = $LASTEXITCODE
}
$out | Select-Object -Last 25 | ForEach-Object { Write-Host ("  " + $_) }
Write-Host ""
if ($code -eq 0) { Write-Host "[OK] 集成冒烟通过" -ForegroundColor Green } else { Write-Host "[FAIL] 集成冒烟失败" -ForegroundColor Red }
exit $code
