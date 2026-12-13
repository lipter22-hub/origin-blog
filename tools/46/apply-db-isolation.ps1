# 4.6 数据隔离：为每个服务创建独立 MySQL 账号，并按表/库授权
#
# 用法：
#   .\tools\46\apply-db-isolation.ps1           创建/更新账号并授权（幂等）
#   .\tools\46\apply-db-isolation.ps1 -Verify   只打印各账号授权情况
#
# 依赖：项目根 .env 中的：
#   Mysql_Password（root 密码）
#   USER_DB_USERNAME / USER_DB_PASSWORD
#   INTERACTION_DB_USERNAME / INTERACTION_DB_PASSWORD
#   ADMIN_DB_USERNAME / ADMIN_DB_PASSWORD
#   CONTENT_DB_USER / CONTENT_DB_PASSWORD
#
# 授权原则（4.6）：
#   · cms_user_svc        → cms_db 的用户域/审计/日志/访问日志/outbox_user
#   · cms_interaction_svc → cms_db 的交互域表 + cms_article_snapshot + outbox_interaction
#   · cms_admin_svc       → cms_db.outbox（AuditEventPublisher 用）
#   · cms_content         → cms_content.*（已在 3G 建好，这里只重置密码）
#   · ai-service 无数据库
param(
    [switch]$Verify
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$envFile = Join-Path $root ".env"
$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
if (-not (Test-Path $envFile)) { Write-Error "找不到 .env：$envFile"; exit 1 }
if (-not (Test-Path $mysql)) { Write-Error "找不到 mysql 客户端：$mysql"; exit 1 }

$envMap = @{}
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { $envMap[$matches[1]] = $matches[2].Trim().Trim('"') }
}
$rootPass = $envMap['Mysql_Password']
$mysqlArgs = @('--host=127.0.0.1', '--port=3306', '--user=root', ("--password=" + $rootPass),
    '--default-character-set=utf8mb4', '-N')

$userTables = @('cms_user','cms_role','cms_role_menu','cms_menu','cms_dept','cms_config',
    'cms_audit_log','cms_log','cms_access_log','outbox_user')
$interTables = @('cms_comment','cms_comment_like','cms_notification','cms_announcement','cms_report',
    'cms_read_history','cms_user_follow','cms_article_snapshot','outbox_interaction')

function Invoke-RootSql([string]$sql) {
    # 规则 6.2：原生命令写 stderr 时会被 EAP=Stop 变成 NativeCommandError，这里临时降级并只看退出码
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $out = & $mysql @mysqlArgs -e $sql 2>&1
        $code = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevEap
    }
    $text = @($out | Where-Object { $_ -is [string] -and $_ -notmatch '^mysql: \[Warning\]' })
    if ($code -ne 0) { Write-Error ("SQL 执行失败：" + ($text -join ' ')) }
    return $text
}

if ($Verify) {
    Write-Host "==> 各账号授权（information_schema）"
    Invoke-RootSql "SELECT CONCAT(GRANTEE, ' ', PRIVILEGE_TYPE, ' ON ', TABLE_SCHEMA, '.', IFNULL(TABLE_NAME, '*')) FROM information_schema.TABLE_PRIVILEGES WHERE GRANTEE LIKE '''cms_%''' UNION SELECT CONCAT(GRANTEE, ' ', PRIVILEGE_TYPE, ' ON ', TABLE_SCHEMA, '.*') FROM information_schema.SCHEMA_PRIVILEGES WHERE GRANTEE LIKE '''cms_%''';" |
        ForEach-Object { Write-Host ("  " + $_) }
    exit 0
}

$user = $envMap['USER_DB_USERNAME']; $userPwd = $envMap['USER_DB_PASSWORD']
$inter = $envMap['INTERACTION_DB_USERNAME']; $interPwd = $envMap['INTERACTION_DB_PASSWORD']
$admin = $envMap['ADMIN_DB_USERNAME']; $adminPwd = $envMap['ADMIN_DB_PASSWORD']
$content = $envMap['CONTENT_DB_USER']; $contentPwd = $envMap['CONTENT_DB_PASSWORD']
foreach ($pair in @(@($user,$userPwd,'USER'), @($inter,$interPwd,'INTERACTION'), @($admin,$adminPwd,'ADMIN'), @($content,$contentPwd,'CONTENT'))) {
    if (-not $pair[0] -or -not $pair[1]) { Write-Error ("缺少 " + $pair[2] + "_DB_* 配置（.env）"); exit 1 }
}

$hosts = @('localhost','127.0.0.1','%')
$sql = New-Object System.Collections.Generic.List[string]
foreach ($h in $hosts) {
    $sql.Add("CREATE USER IF NOT EXISTS '$user'@'$h' IDENTIFIED WITH mysql_native_password BY '$userPwd';")
    $sql.Add("CREATE USER IF NOT EXISTS '$inter'@'$h' IDENTIFIED WITH mysql_native_password BY '$interPwd';")
    $sql.Add("CREATE USER IF NOT EXISTS '$admin'@'$h' IDENTIFIED WITH mysql_native_password BY '$adminPwd';")
}
$sql.Add("ALTER USER '$content'@'localhost' IDENTIFIED BY '$contentPwd';")
$sql.Add("ALTER USER '$content'@'%' IDENTIFIED BY '$contentPwd';")

foreach ($hostName in $hosts) {
    foreach ($t in $userTables) { $sql.Add("GRANT SELECT,INSERT,UPDATE,DELETE ON cms_db.$t TO '$user'@'$hostName';") }
    foreach ($t in $interTables) { $sql.Add("GRANT SELECT,INSERT,UPDATE,DELETE ON cms_db.$t TO '$inter'@'$hostName';") }
    $sql.Add("GRANT SELECT,INSERT,UPDATE,DELETE ON cms_db.outbox TO '$admin'@'$hostName';")
}
$sql.Add("FLUSH PRIVILEGES;")

Write-Host "==> 创建账号并授权（cms_db 表级 + cms_content 整库）"
Invoke-RootSql ($sql -join "`r`n") | Out-Null
Write-Host "[OK] 4.6 数据隔离账号与授权已应用"

Write-Host ""
Write-Host "==> 正向验证（只读各自表）"
foreach ($case in @(
    @($user, $userPwd, 'cms_db', 'cms_user'),
    @($inter, $interPwd, 'cms_db', 'cms_comment'),
    @($admin, $adminPwd, 'cms_db', 'outbox'),
    @($content, $contentPwd, 'cms_content', 'cms_article'))) {
    $a = @('--host=127.0.0.1','--port=3306',('--user=' + $case[0]),('--password=' + $case[1]),'-N','--connect-timeout=5','-e',("SELECT COUNT(*) FROM $($case[2]).$($case[3]);"))
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try { $v = (& $mysql @a 2>$null | Where-Object { $_ -match '^\d+$' } | Select-Object -First 1) }
    finally { $ErrorActionPreference = $prevEap }
    Write-Host ("  {0,-22} -> {1}.{2} = {3}" -f $case[0], $case[2], $case[3], $(if ($v) { $v } else { 'DENIED' }))
}
