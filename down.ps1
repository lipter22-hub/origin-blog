# 一键停止 compose 栈（在仓库根目录执行）
#
# 只停容器，不动 Docker Desktop、不动 MySQL8（本机服务）。
# 完整收工流程见 docs/HANDOFF.md 的「收工状态」一节。
#
# 用法：
#   .\down.ps1          → 停中间件（开发用）
#   .\down.ps1 -Prod    → 停中间件 + 六个后端 + 两个前端（与 up.ps1 -Prod 对应）

param([switch]$Prod)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$compose = Join-Path $root "deploy\docker-compose.yml"
$prodCompose = Join-Path $root "deploy\docker-compose.prod.yml"
$envFile = Join-Path $root ".env"

if (-not (Test-Path $compose)) { Write-Host "找不到 $compose" -ForegroundColor Red; exit 1 }
if ($Prod -and -not (Test-Path $prodCompose)) { Write-Host "找不到 $prodCompose" -ForegroundColor Red; exit 1 }

$dockerArgs = @("compose", "-f", $compose)
if ($Prod) { $dockerArgs += @("-f", $prodCompose) }
$dockerArgs += @("--env-file", $envFile, "stop")

Write-Host "docker $($dockerArgs -join ' ')" -ForegroundColor DarkGray

# 原生命令会把进度写 stderr，Stop 模式下会被 2>&1 打断
$prevEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& docker @dockerArgs
$ErrorActionPreference = $prevEap
$code = $LASTEXITCODE

Write-Host ""
$prevEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& docker ps -a --filter "label=com.docker.compose.project=my_cms" --format "  {{.Names}}`t{{.Status}}"
$ErrorActionPreference = $prevEap
exit $code
