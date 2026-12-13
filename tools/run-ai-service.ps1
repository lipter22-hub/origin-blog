# 启动 AI 能力服务（在仓库根目录执行）
#
# 阶段 3.4 拆出的独立服务，端口 8085。
# 依赖：.env 里的 DASHSCOPE_API_KEY、Redis(:6479)、Milvus(:19530)。
#
# 注意：RagService 在 @PostConstruct 里连 Milvus，连不上本服务就起不来。
#       这是刻意的（故障隔离）：Milvus 挂了只影响 AI，主站照常。

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot | Split-Path -Parent

$envFile = Join-Path $root ".env"
if (-not (Test-Path $envFile)) { Write-Error "找不到 .env（应在项目根目录）"; exit 1 }

# 注入环境变量（与 run-backend.ps1 同一套）
$count = 0
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim().Trim('"'), "Process")
        $count++
    }
}
Write-Host "已从 .env 注入 $count 个环境变量" -ForegroundColor DarkGray

$jar = Join-Path $root "backend\cms-ai-service\target\cms-ai-service-0.0.1-SNAPSHOT.jar"
if (-not (Test-Path $jar)) { Write-Error "找不到 jar，先在 backend/ 下执行 mvn package"; exit 1 }

Write-Host "启动 ai-service（业务 8085）..." -ForegroundColor Cyan
& "D:\JavaJDK\bin\java.exe" -jar $jar
