# 3G 网关路由切换 / 回滚（只改配置文件，不重启服务）
#
# 背景：当前 gateway 所有业务路径都路由到 cms-admin（backend 路由）。
# 3G 切换要做两件事：
#   1. 新增 content-management 路由（order: -1），指向 cms-content-service
#   2. 从 backend 路由的 Path 列表中【移除】管理端路径（避免同路径双路由）
#
# 用法：
#   .\tools\3g\switch-gateway.ps1            # 切到内容域
#   .\tools\3g\switch-gateway.ps1 -Revert    # 回滚到切换前
#
# 注意：改完必须重启网关才生效（tools\run-gateway.ps1），重启前请确认已过第⑦步验证闸门。

param(
    [switch]$Revert
)

$ErrorActionPreference = 'Continue'

# tools/3g/switch-gateway.ps1 -> 项目根
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$ymlPath = Join-Path $projectRoot 'backend\cms-gateway\src\main\resources\application.yml'
$bakPath = Join-Path $projectRoot 'tools\3g\application.yml.bak'

if (-not (Test-Path $ymlPath)) {
    Write-Host "[FAIL] 找不到网关配置: $ymlPath" -ForegroundColor Red
    exit 1
}

# ---------------- 回滚 ----------------
if ($Revert) {
    if (-not (Test-Path $bakPath)) {
        Write-Host "[FAIL] 没有备份文件 $bakPath，无法回滚" -ForegroundColor Red
        exit 1
    }
    Copy-Item $bakPath $ymlPath -Force
    Write-Host "[OK] 网关配置已回滚（来自 $bakPath），请重启网关生效" -ForegroundColor Green
    exit 0
}

# ---------------- 切换 ----------------
if (-not (Test-Path $bakPath)) { Copy-Item $ymlPath $bakPath -Force; Write-Host "==> 已备份原配置: $bakPath" } else { Write-Host "==> 复用已有原始备份: $bakPath（保证 -Revert 始终回到切换前）" }
Write-Host "==> 已备份原配置: $bakPath"

$lines = [System.Collections.Generic.List[string]]([System.IO.File]::ReadAllLines($ymlPath, [System.Text.Encoding]::UTF8))

# 管理端路径（迁到内容域）
$mgmtPaths = @(
    '/article/**', '/my_article/**', '/category/**', '/tag/**', '/series/**',
    '/page/**', '/attachment/**', '/upload/**', '/contents/**'
)
# backend 保留的路径
$backendPaths = @(
    '/public/**', '/auth/**', '/user/**', '/admin/**', '/sitemap.xml', '/robots.txt',
    '/comment/**', '/notification/**', '/announcement/**', '/dashboard/**',
    '/log/**', '/menu/**', '/dept/**', '/report/**', '/statistics/**'
)

# 注意：Path 行必须先拼成变量再放进数组。
# 直接写 `'... - Path=' + (...)` 放进 @(...) 会被 PowerShell 拆成两个元素，导致 YAML 行被截断（实测踩过）。
$routePathLine = '                - Path=' + ($mgmtPaths -join ',')
$newRoute = @(
    '            # 3G：内容域管理路由（必须排在 backend 之前，管理路径已从 backend 移除，双保险）',
    '            - id: content-management',
    '              uri: ${CMS_CONTENT_URI:lb://cms-content-service}',
    '              order: -1',
    '              predicates:',
    $routePathLine
)

# 1) 若已存在 content-management 路由则先移除（保证脚本可重复执行）
$routeIdIdx = -1
for ($i = 0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -match '^\s*-\s*id:\s*content-management\s*$') { $routeIdIdx = $i; break }
}
if ($routeIdIdx -ge 0) {
    # 路由块以 - id 为锚点；上面的说明注释也一起删
    $startIdx = $routeIdIdx
    if ($startIdx -gt 0 -and $lines[$startIdx - 1] -match '^\s*#\s*3G：内容域管理路由') { $startIdx = $startIdx - 1 }
    # 结束位置 = 下一个【非本路由】的 "- id:" 行之前
    $endIdx = $lines.Count - 1
    for ($i = $routeIdIdx + 1; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match '^\s*-\s*id:\s*' -and $lines[$i] -notmatch 'content-management') { $endIdx = $i - 1; break }
    }
    $lines.RemoveRange($startIdx, $endIdx - $startIdx + 1)
    Write-Host "  [INFO] 已移除旧的 content-management 路由块（$($endIdx - $startIdx + 1) 行）"
}

# 2) 插入 content-management 路由（放在 backend 路由之前）
$insertAt = -1
for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^\s*-\s*id:\s*backend\s*$') { $insertAt = $i; break } }
if ($insertAt -lt 0) {
    Write-Host "[FAIL] 找不到 backend 路由定义（- id: backend）" -ForegroundColor Red
    exit 1
}
$lines.InsertRange($insertAt, [string[]]$newRoute)
Write-Host "  [OK] 已插入 content-management 路由（order: -1）"

# 3) 重写 backend 的 Path 谓词（移除管理路径）
$replaced = $false
for ($i = 0; $i -lt $lines.Count; $i++) {
    if ($lines[$i] -match '^\s*-\s*Path=/public/\*\*') {
        $indent = ($lines[$i] -replace '^(\s*).*$', '$1')
        $lines[$i] = $indent + '- Path=' + ($backendPaths -join ',')
        $replaced = $true
        break
    }
}
if (-not $replaced) {
    Write-Host "[FAIL] 未找到 backend 的 Path=/public/** 行" -ForegroundColor Red
    exit 1
}
Write-Host "  [OK] backend 路由已移除管理路径（管理端共 $($mgmtPaths.Count) 组路径迁到内容域）"

[System.IO.File]::WriteAllLines($ymlPath, $lines, (New-Object System.Text.UTF8Encoding($false)))

Write-Host ""
Write-Host "==> 切换后确认:"
Select-String -Path $ymlPath -Pattern 'id: content-management|uri:.*cms-content-service|Path=/public|Path=/article' | ForEach-Object { Write-Host ('  ' + $_.Line.Trim()) }
Write-Host ""
Write-Host "[OK] 网关配置已切换。重启网关后生效：.\tools\run-gateway.ps1" -ForegroundColor Green
