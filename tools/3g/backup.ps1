# 3G 切换前置备份（2026-11-17）
#
# 作用：在不可逆操作（删 cms_db 旧内容表）之前，把下列资产落盘到备份目录：
#   1. cms_db 的 11 张内容表 + cms_article_snapshot（交互域读模型）
#   2. cms_content 全库
#   3. git 全量 bundle（含所有分支）
#   4. docs 本地知识库 zip
#
# 用法：在项目根或任意目录执行均可（脚本自己定位项目根）
#   .\tools\3g\backup.ps1
#
# 输出：C:\Users\<用户>\my_cms_backup\3g_<yyyyMMdd_HHmm>\

$ErrorActionPreference = 'Continue'

# 定位项目根：tools/3g/backup.ps1 -> 上两级
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Set-Location $projectRoot

# 加载 .env（数据库密码等）
$envFile = Join-Path $projectRoot '.env'
if (-not (Test-Path $envFile)) {
    Write-Host "[FAIL] 找不到 .env" -ForegroundColor Red
    exit 1
}
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2].Trim(), 'Process')
    }
}
$dbPassword = $env:Mysql_Password
if (-not $dbPassword) {
    Write-Host "[FAIL] .env 里没有 Mysql_Password" -ForegroundColor Red
    exit 1
}

$mysqldump = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe'
if (-not (Test-Path $mysqldump)) {
    $cmd = Get-Command mysqldump -ErrorAction SilentlyContinue
    if ($cmd) { $mysqldump = $cmd.Source } else {
        Write-Host "[FAIL] 找不到 mysqldump" -ForegroundColor Red
        exit 1
    }
}

$ts = Get-Date -Format 'yyyyMMdd_HHmm'
$backupDir = Join-Path (Join-Path $env:USERPROFILE 'my_cms_backup') ("3g_$ts")
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

# cms_db 内容表（与复制脚本同一份清单）
$contentTables = @(
    'cms_article', 'cms_article_tag', 'cms_series', 'cms_series_article',
    'cms_category', 'cms_tag', 'cms_page', 'cms_attachment',
    'cms_article_version', 'cms_article_like', 'cms_article_favorite'
)

Write-Host "==> 备份目录: $backupDir"

# 1) cms_db 内容表
$dumpArgs = @(
    '--host=127.0.0.1', '--port=3306', '--user=root', "--password=$dbPassword",
    '--single-transaction', '--no-tablespaces', '--skip-lock-tables',
    '--default-character-set=utf8mb4',
    "--result-file=$backupDir\cms_db_content_tables.sql",
    'cms_db'
) + $contentTables
& $mysqldump @dumpArgs 2>$null
if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] cms_db 内容表导出失败" -ForegroundColor Red; exit 1 }
Write-Host "  [OK] cms_db 内容表 -> cms_db_content_tables.sql"

# 2) cms_db 文章快照（交互域读模型，不复制但需要备份）
& $mysqldump '--host=127.0.0.1' '--port=3306' '--user=root' "--password=$dbPassword" `
    '--single-transaction' '--no-tablespaces' '--skip-lock-tables' '--default-character-set=utf8mb4' `
    "--result-file=$backupDir\cms_db_article_snapshot.sql" 'cms_db' 'cms_article_snapshot' 2>$null
if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] cms_article_snapshot 导出失败" -ForegroundColor Red; exit 1 }
Write-Host "  [OK] cms_article_snapshot -> cms_db_article_snapshot.sql"

# 3) cms_content 全库
& $mysqldump '--host=127.0.0.1' '--port=3306' '--user=root' "--password=$dbPassword" `
    '--single-transaction' '--no-tablespaces' '--skip-lock-tables' '--default-character-set=utf8mb4' `
    "--result-file=$backupDir\cms_content_full.sql" 'cms_content' 2>$null
if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] cms_content 全库导出失败" -ForegroundColor Red; exit 1 }
Write-Host "  [OK] cms_content 全库 -> cms_content_full.sql"

# 4) git bundle
$bundle = Join-Path $backupDir "my_cms_$ts.bundle"
& git bundle create $bundle --all 2>$null | Out-Null
if (Test-Path $bundle) { Write-Host "  [OK] git bundle -> my_cms_$ts.bundle" } else { Write-Host "  [WARN] git bundle 失败" -ForegroundColor Yellow }

# 5) docs 备份（调用现有脚本）
if (Test-Path (Join-Path $projectRoot 'tools\backup-docs.ps1')) {
    & (Join-Path $projectRoot 'tools\backup-docs.ps1') | Select-Object -Last 1
}

# 6) 清单
$head = (& git rev-parse HEAD) 2>$null
$manifest = @(
    "3G cutover backup",
    "time=$((Get-Date).ToString('yyyy-MM-dd HH:mm:ss'))",
    "gitHead=$head",
    "cms_db tables=$($contentTables -join ',')"
) -join "`r`n"
[System.IO.File]::WriteAllText((Join-Path $backupDir 'MANIFEST.txt'), $manifest, (New-Object System.Text.UTF8Encoding($false)))

# 7) 自检：所有文件非空
Write-Host ""
Write-Host "==> 备份文件自检:"
$allOk = $true
Get-ChildItem $backupDir -File | ForEach-Object {
    $ok = $_.Length -gt 0
    if (-not $ok) { $allOk = $false }
    Write-Host ("  {0,-40} {1,10:N0} bytes  {2}" -f $_.Name, $_.Length, $(if ($ok) { 'OK' } else { 'EMPTY!' }))
}
if (-not $allOk) { Write-Host "[FAIL] 存在空文件，请检查" -ForegroundColor Red; exit 1 }
Write-Host ""
Write-Host "[OK] 备份完成: $backupDir" -ForegroundColor Green

# ============================================================
# 7) 校验文件（P-3 审查响应）：数据库表 CHECKSUM + 备份文件 SHA256
# ============================================================
$checkLines = New-Object System.Collections.Generic.List[string]
$checkLines.Add("3G backup checksums  " + (Get-Date).ToString('yyyy-MM-dd HH:mm:ss'))
$mysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (-not (Test-Path $mysqlBin)) { $mc = Get-Command mysql -ErrorAction SilentlyContinue; if ($mc) { $mysqlBin = $mc.Source } else { $mysqlBin = $null } }
if ($mysqlBin) {
    (& $mysqlBin '--host=127.0.0.1' '--port=3306' '--user=root' "--password=$dbPassword" '--default-character-set=utf8mb4' -N -e "CHECKSUM TABLE cms_db.cms_article, cms_content.cms_article;") 2>$null | ForEach-Object { $checkLines.Add("db  " + $_) }
} else {
    $checkLines.Add("db  mysql client not found - CHECKSUM skipped")
}
Get-ChildItem $backupDir -File | Where-Object { $_.Extension -in '.sql', '.bundle' } | ForEach-Object {
    $checkLines.Add(("sha256  {0}  {1}" -f $_.Name, (Get-FileHash $_.FullName -Algorithm SHA256).Hash))
}
[System.IO.File]::WriteAllLines((Join-Path $backupDir 'CHECKSUMS.txt'), $checkLines, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "  [OK] 校验文件 -> CHECKSUMS.txt"
