# 4.3-C：把交互域管理路径 + WebSocket 从主站切到 interaction-service
#
# 用法：
#   .\tools\4c\switch-gateway-interaction.ps1             切换
#   .\tools\4c\switch-gateway-interaction.ps1 -Revert     回滚
#
# 修改内容：
#   1) 在 backend 之前插入 interaction-management 路由（order: -1）
#      Path=/comment/**,/notification/**,/announcement/**,/report/**
#   2) 在 backend-ws 之前插入 interaction-ws 路由（order: -1）Path=/ws/**
#   3) backend 路由 Path 移除 /comment /notification /announcement /report
# 幂等：重复执行会先移除已有 4.3 路由块再插入。
param(
    [switch]$Revert
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$ymlPath = Join-Path $root "backend\cms-gateway\src\main\resources\application.yml"
$bakPath = Join-Path $root "tools\4c\application.yml.4c.bak"
$enc = New-Object System.Text.UTF8Encoding($true)

if (-not (Test-Path $ymlPath)) { Write-Error "找不到网关配置: $ymlPath"; exit 1 }

function Remove-InteractionRoutes([System.Collections.Generic.List[string]]$lines) {
    # 移除 4.3 注释行 + 路由块（management / ws 两个）
    for ($pass = 0; $pass -lt 2; $pass++) {
        $idPattern = if ($pass -eq 0) { 'id:\s*interaction-management\s*$' } else { 'id:\s*interaction-ws\s*$' }
        $routeIdx = -1
        for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match $idPattern) { $routeIdx = $i; break } }
        if ($routeIdx -lt 0) { continue }
        $startIdx = $routeIdx
        if ($startIdx -gt 0 -and $lines[$startIdx - 1] -match '^\s*#\s*4\.3：') { $startIdx = $startIdx - 1 }
        $endIdx = $lines.Count - 1
        for ($i = $routeIdx + 1; $i -lt $lines.Count; $i++) {
            if ($lines[$i] -match '^\s*-\s*id:\s*' -and $lines[$i] -notmatch 'interaction-') { $endIdx = $i - 1; break }
        }
        $lines.RemoveRange($startIdx, $endIdx - $startIdx + 1)
        Write-Host "  [INFO] 已移除旧的 $idPattern 路由块（$($endIdx - $startIdx + 1) 行）"
    }
}

if ($Revert) {
    if (-not (Test-Path $bakPath)) { Write-Error "找不到备份: $bakPath（无法回滚）"; exit 1 }
    Copy-Item $bakPath $ymlPath -Force
    Write-Host "[OK] 网关配置已回滚（来自 $bakPath），请重启网关生效"
    exit 0
}

# 备份（只在不存在时创建，保证 -Revert 永远回到切换前）
if (-not (Test-Path $bakPath)) {
    Copy-Item $ymlPath $bakPath -Force
    Write-Host "==> 已备份原配置: $bakPath"
} else {
    Write-Host "==> 复用已有原始备份: $bakPath（保证 -Revert 回到切换前）"
}

$lines = [System.Collections.Generic.List[string]]([System.IO.File]::ReadAllLines($ymlPath, [System.Text.Encoding]::UTF8))
Remove-InteractionRoutes $lines

# 1) 定位 / 修改 backend Path 行
$backendPathIdx = -1
for ($i = 0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -match '^\s*-\s*Path=/public/\*\*' ) { $backendPathIdx = $i; break }
}
if ($backendPathIdx -lt 0) { Write-Error "未找到 backend 路由的 Path 行（/public/**）"; exit 1 }
$newBackendPath = $lines[$backendPathIdx].
    Replace(',/comment/**','').
    Replace(',/notification/**','').
    Replace(',/announcement/**','').
    Replace(',/report/**','')
$lines[$backendPathIdx] = $newBackendPath
Write-Host "  [OK] backend 路由已移除 4 组交互域管理路径"

# 2) 插入 interaction-management（backend 之前）
$backendIdIdx = -1
for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^\s*-\s*id:\s*backend\s*$') { $backendIdIdx = $i; break } }
if ($backendIdIdx -lt 0) { Write-Error "未找到 backend 路由 id 行"; exit 1 }
$mgmtBlock = @(
    '            # 4.3：交互域管理路由（必须排在 backend 之前；管理路径已从 backend 移除，双保险）',
    '            - id: interaction-management',
    '              uri: ${CMS_INTERACTION_URI:lb://cms-interaction-service}',
    '              order: -1',
    '              predicates:',
    '                - Path=/comment/**,/notification/**,/announcement/**,/report/**'
)
$lines.InsertRange($backendIdIdx, [string[]]$mgmtBlock)
Write-Host "  [OK] 已插入 interaction-management 路由（order: -1）"

# 3) 插入 interaction-ws（backend-ws 之前）
$wsIdIdx = -1
for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^\s*-\s*id:\s*backend-ws\s*$') { $wsIdIdx = $i; break } }
if ($wsIdIdx -lt 0) { Write-Error "未找到 backend-ws 路由 id 行"; exit 1 }
$wsBlock = @(
    '            # 4.3：WebSocket 通知推送迁到交互域（SockJS 仍走 HTTP 路由）',
    '            - id: interaction-ws',
    '              uri: ${CMS_INTERACTION_URI:lb://cms-interaction-service}',
    '              order: -1',
    '              predicates:',
    '                - Path=/ws/**'
)
$lines.InsertRange($wsIdIdx, [string[]]$wsBlock)
Write-Host "  [OK] 已插入 interaction-ws 路由（order: -1）"

[System.IO.File]::WriteAllLines($ymlPath, $lines, $enc)
Write-Host ""
Write-Host "==> 切换后确认:"
Select-String -Path $ymlPath -Pattern 'interaction-management|interaction-ws|Path=/comment|Path=/public/\*\*' | ForEach-Object { Write-Host ("  - " + $_.Line.Trim()) }
Write-Host ""
Write-Host "[OK] 网关配置已切换。重启网关后生效：.\tools\run-gateway.ps1"