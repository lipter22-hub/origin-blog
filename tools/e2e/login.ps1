# 生成 E2E 登录态（tools/e2e/.auth.json）
# 前提：网关 8080、Redis 容器 cms-redis 在运行；账号 admin/test 存在
# 用法：.\tools\e2e\login.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$enc = New-Object System.Text.UTF8Encoding($false)

function Get-LoginResult([string]$username, [string]$password) {
    $hdr = Join-Path $env:TEMP ("e2e-h-" + $username + ".txt")
    $img = Join-Path $env:TEMP ("e2e-c-" + $username + ".jpg")
    & curl.exe -s -D $hdr -o $img --max-time 20 'http://localhost:8080/auth/captcha' | Out-Null
    $key = ((Get-Content $hdr | Where-Object { $_ -match '^captcha-key:' }) -replace '^captcha-key:\s*', '').Trim()
    $code = ((& docker exec cms-redis redis-cli GET "captcha:$key" 2>$null) -join '').Trim()
    $body = Join-Path $env:TEMP ("e2e-l-" + $username + ".json")
    [System.IO.File]::WriteAllText($body, ('{"username":"' + $username + '","password":"' + $password + '","captchaCode":"' + $code + '","captchaKey":"' + $key + '"}'), $enc)
    $resp = & curl.exe -s --max-time 20 -H 'Content-Type: application/json' --data-binary "@$body" 'http://localhost:8080/auth/login'
    Remove-Item $hdr, $img, $body -Force -ErrorAction SilentlyContinue
    $json = $resp | ConvertFrom-Json
    if ($json.code -ne 200) { throw "登录失败（$username）：$($json.msg)" }
    return $json
}

$admin = Get-LoginResult 'admin' '123456'
$user = Get-LoginResult 'test' '123456'

$auth = @{
    adminToken = $admin.data.token
    userToken  = $user.data.token
    adminUser  = @{ id = 1; username = 'admin'; nickname = $admin.data.nickName; role = $admin.data.role; avatar = $admin.data.avatar }
    webUser    = @{ id = $user.data.userId; username = 'test'; nickname = $user.data.nickName; role = $user.data.role; avatar = $user.data.avatar }
}
$target = Join-Path $PSScriptRoot '.auth.json'
[System.IO.File]::WriteAllText($target, ($auth | ConvertTo-Json -Depth 5), $enc)
Write-Host "[OK] 已写入 $target"
Write-Host "     admin token: 长度 $($auth.adminToken.Length) / test token: 长度 $($auth.userToken.Length)"
