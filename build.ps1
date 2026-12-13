# 一键构建后端（在仓库根目录执行）
#
# 为什么需要这个脚本：
#   目录重构后 Maven 项目在 backend/ 下，直接跑 mvn 要先 cd backend。
#   这个脚本让你保持在仓库根，习惯不变。
#
# 用法：
#   .\build.ps1              → mvn clean package -DskipTests（只打包）
#   .\build.ps1 -Test        → mvn clean test（跑测试）
#   .\build.ps1 -Online      → 允许联网（首次拉依赖时用）
#
# 注意（规则 34）：打包前必须停掉正在运行的后端，否则
#   jar 被占用 → clean 失败，或产出 0.5MB 的瘦 jar（正常约 200MB）。

param(
    [switch]$Test,
    [switch]$Online
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

# 加载 .env（测试需要 JWT_SECRET / MySQL 密码等）
$envFile = Join-Path $root ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim().Trim('"'), "Process")
        }
    }
}

# 注意：PowerShell 会把单元素数组 @("-o") 展开成字符串，必须显式声明 [string[]]；
# 否则下面 @offline splat 会被当成字符串处理，Maven 收到孤立的 "-" 而报 Unknown lifecycle phase。
[string[]]$offline = if ($Online) { @() } else { @("-o") }
[string[]]$goal = if ($Test) { @("clean", "test") } else { @("clean", "package", "-DskipTests") }

Push-Location (Join-Path $root "backend")
try {
    # 原生命令会把进度写 stderr，Stop 模式下会被 2>&1 打断
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & mvn @offline @goal
    $ErrorActionPreference = $prevEap
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}

if ($code -ne 0) {
    Write-Host "构建失败（exit=$code）" -ForegroundColor Red
    exit $code
}

if (-not $Test) {
    $jar = Join-Path $root "backend\cms-admin\target\cms-admin-0.0.1-SNAPSHOT.jar"
    if (Test-Path $jar) {
        $mb = [math]::Round((Get-Item $jar).Length / 1MB, 1)
        $color = if ($mb -gt 30) { "Green" } else { "Red" }
        Write-Host "产物: $mb MB" -ForegroundColor $color
        if ($mb -le 30) { Write-Host "⚠️ 小于 30MB，是瘦 jar（正常约 200MB）—— 检查是否在打包时占用了 jar" -ForegroundColor Red }
    }
}
