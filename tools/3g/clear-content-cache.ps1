# 3G 切换：清理内容域 Redis 缓存
#
# 为什么需要：3F 期间公开读已经走内容域，Redis 里可能有旧内容（articleDetail/hotArticles 等）。
# 3G 重跑复制脚本后 cms_content 数据变化，如果不清缓存，用户最多会看到 30~60 分钟旧数据。
#
# 用法：
#   .\tools\3g\clear-content-cache.ps1          # 只删 content:*（推荐）
#   .\tools\3g\clear-content-cache.ps1 -DryRun  # 只列出不删除
#
# 注意：只删内容域前缀，不动 admin 的缓存 key（admin 迁移期不再使用内容缓存）。

param(
    [switch]$DryRun
)

$ErrorActionPreference = 'Continue'

$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)

# 找 redis 容器
$container = docker ps --format '{{.Names}}' 2>$null | Where-Object { $_ -match 'redis' } | Select-Object -First 1
if (-not $container) {
    Write-Host "[FAIL] 没找到运行中的 redis 容器（docker ps）" -ForegroundColor Red
    exit 1
}

# 加载 .env 里的 redis 密码（如果有）
$redisPassword = $null
$envFile = Join-Path $projectRoot '.env'
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*REDIS_PASSWORD\s*=\s*(.*)$') { $redisPassword = $matches[1].Trim() }
    }
}
$authArgs = @()
if ($redisPassword) { $authArgs = @('-a', $redisPassword, '--no-auth-warning') }

Write-Host "==> Redis 容器: $container"
$keys = @(& docker exec $container redis-cli @authArgs --scan --pattern 'content:*' 2>$null)
Write-Host "  匹配 content:* 键数量: $($keys.Count)"
if ($keys.Count -eq 0) {
    Write-Host "[OK] 没有需要清理的内容域缓存" -ForegroundColor Green
    exit 0
}
$keys | Select-Object -First 20 | ForEach-Object { Write-Host "    $_" }
if ($keys.Count -gt 20) { Write-Host "    ...（其余 $($keys.Count - 20) 个省略）" }

if ($DryRun) {
    Write-Host "[DRY-RUN] 未删除任何键" -ForegroundColor Yellow
    exit 0
}

# 分批删除（避免单条命令参数过长）
$batchSize = 200
$deleted = 0
for ($i = 0; $i -lt $keys.Count; $i += $batchSize) {
    $batch = $keys[$i..([math]::Min($i + $batchSize - 1, $keys.Count - 1))]
    & docker exec $container redis-cli @authArgs DEL @batch 2>$null | Out-Null
    $deleted += $batch.Count
}
$remain = @(& docker exec $container redis-cli @authArgs --scan --pattern 'content:*' 2>$null)
Write-Host "  已删除: $deleted 个；剩余 content:*: $($remain.Count)"
if ($remain.Count -eq 0) { Write-Host "[OK] 内容域缓存已清空" -ForegroundColor Green } else { Write-Host "[WARN] 仍有残留，请重跑" -ForegroundColor Yellow }
