# 从项目根目录启动后端（自动从 .env 注入环境变量）
# 用法: .\tools\run-backend.ps1
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Test-Path ".env")) { Write-Error "找不到 .env（应在项目根目录）"; exit 1 }

Get-Content ".env" | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim().Trim('"'), "Process")
    }
}

$jar = "backend\cms-admin\target\cms-admin-0.0.1-SNAPSHOT.jar"
if (-not (Test-Path $jar)) { Write-Error "找不到 jar，先执行 mvn package"; exit 1 }

# ── 为什么用环境变量而不是 -Dspring.profiles.active=dev ──────────────
# Windows PowerShell 5.1 会把带点的参数在【点】处拆开传给原生 exe：
#   & java -Dspring.profiles.active=dev -jar x.jar
#   → java 收到 "-Dspring" 和 ".profiles.active=dev"
#   → 报 java.lang.ClassNotFoundException: /profiles/active=dev
# 实测：写成 "-Dspring.profiles.active=dev"（整体加引号）也能work，
#       但极易被后来人"顺手去掉引号"改坏。
# 用 SPRING_PROFILES_ACTIVE 环境变量可完全绕开这个解析问题（Spring Boot 原生支持）。
$env:SPRING_PROFILES_ACTIVE = "dev"

Write-Host "工作目录: $root"
Write-Host "已从 .env 注入 $((Get-Content '.env' | Where-Object { $_ -match '^\s*[A-Za-z_]' }).Count) 个环境变量"
Write-Host "激活 profile: $env:SPRING_PROFILES_ACTIVE"
Write-Host "启动后端（业务 8081 / 监控 8082）..."
& "D:\JavaJDK\bin\java.exe" -jar $jar