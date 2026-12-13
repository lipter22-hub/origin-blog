# 备份本地知识库（docs/ 是 gitignored 的内部文档，git bundle 不含它们）
#
# 背景：项目把 docs/ 设为本地私有（不公开到 Gitee），但 git bundle 只包含 git 跟踪文件，
# 未跟踪的 docs 不在任何版本备份里。这个脚本把 docs/ 打包成带时间戳的 zip，
# 放到 C:\Users\<user>\my_cms_backup\，并保留最近 30 份。
#
# 用法（项目根执行）：
#   .\tools\backup-docs.ps1
#
# 注意：脚本文件必须保留 UTF-8 BOM（Windows PowerShell 5.1 中文解析问题，见 CLAUDE 规则 6.1）。

$ErrorActionPreference = "Continue"

$root = Split-Path -Parent $PSScriptRoot
$docsDir = Join-Path $root 'docs'
if (-not (Test-Path $docsDir)) {
    Write-Host "[FAIL] 找不到 docs 目录: $docsDir" -ForegroundColor Red
    exit 1
}

$backupDir = Join-Path $env:USERPROFILE 'my_cms_backup'
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

$stamp = Get-Date -Format 'yyyyMMdd_HHmm'
$zipPath = Join-Path $backupDir ("docs_" + $stamp + ".zip")
$tmpDir = Join-Path $env:TEMP ("cms_docs_" + $stamp)

# 1) 复制到临时目录（顺便把 .env.example 一起带上，便于恢复环境变量清单）
if (Test-Path $tmpDir) { Remove-Item $tmpDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $tmpDir | Out-Null
Copy-Item $docsDir (Join-Path $tmpDir 'docs') -Recurse -Force
$envExample = Join-Path $root '.env.example'
if (Test-Path $envExample) { Copy-Item $envExample (Join-Path $tmpDir '.env.example') -Force }

# 2) 压缩
Compress-Archive -Path (Join-Path $tmpDir '*') -DestinationPath $zipPath -Force
Remove-Item $tmpDir -Recurse -Force

if (Test-Path $zipPath) {
    $sizeKb = [math]::Round((Get-Item $zipPath).Length / 1KB, 1)
    Write-Host ("[OK] docs 已备份: " + $zipPath + "  (" + $sizeKb + " KB)") -ForegroundColor Green
} else {
    Write-Host "[FAIL] 备份失败" -ForegroundColor Red
    exit 1
}

# 3) 只保留最近 30 份 docs 备份，避免占满磁盘
$old = Get-ChildItem $backupDir -Filter 'docs_*.zip' | Sort-Object LastWriteTime -Descending | Select-Object -Skip 30
if ($old) {
    $old | ForEach-Object { Remove-Item $_.FullName -Force }
    Write-Host ("[OK] 已清理旧备份 " + @($old).Count + " 份（保留最近 30 份）") -ForegroundColor Yellow
}
