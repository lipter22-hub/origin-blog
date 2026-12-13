# 启动用户域服务（阶段 4.4）
#
# 必须在【项目根目录】执行：.env 在那里。
# 端口：业务 8086 / 监控 9086。
#
# 需要 .env 里：
#   INTERNAL_SIGNING_SECRET（内部签名校验）
#   Mysql_Password          （过渡期共用 cms_db 的 root 密码）
#   Mail_send_Username / Mail_send_Password（注册/找回密码邮件）
param(
    [string]$Jar = "",
    [switch]$SkipEnv
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not $Jar) {
    $Jar = Join-Path $root "backend\cms-user-service\target\cms-user-service-0.0.1-SNAPSHOT.jar"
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

Write-Host "启动用户域服务（业务 8086 / 监控 9086）..." -ForegroundColor Cyan
# 规则 2.1：必须用全路径 java
& "D:\JavaJDK\bin\java.exe" -jar $Jar
