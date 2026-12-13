# 启动交互域服务（阶段 4.3）
#
# 必须在【项目根目录】执行：.env 在那里。
# 端口：业务 8084 / 监控 9084。
#
# 需要 .env 里：
#   INTERNAL_SIGNING_SECRET（内部签名校验）
#   Mysql_Password          （过渡期共用 cms_db 的 root 密码）
param(
    [string]$Jar = "",
    [switch]$SkipEnv
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not $Jar) {
    $Jar = Join-Path $root "backend\cms-interaction-service\target\cms-interaction-service-0.0.1-SNAPSHOT.jar"
}
if (-not (Test-Path $Jar)) {
    Write-Error "找不到 jar：$Jar`n请先在 backend/ 下执行 mvn package -DskipTests"
    exit 1
}

if (-not $SkipEnv) {
    $envFile = Join-Path $root ".env"
    if (Test-Path $envFile) {
        $count = 0
        Get-Content $envFile | ForEach-Object {
            if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
                [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim(), "Process")
                $count++
            }
        }
        Write-Host "已从 .env 注入 $count 个环境变量"
    }
}

Write-Host "启动交互域服务（业务 8084 / 监控 9084）..." -ForegroundColor Cyan
# 规则 2.1：必须用全路径 java
& "D:\JavaJDK\bin\java.exe" -jar $Jar
