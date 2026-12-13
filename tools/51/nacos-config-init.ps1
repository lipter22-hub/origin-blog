# 5.1 Nacos Config 发布脚本
#
# 用法：
#   .\tools\51\nacos-config-init.ps1                    发布 deploy/nacos/configs/dev/*.yml 到 dev namespace
#   .\tools\51\nacos-config-init.ps1 -Verify            只读：列出 namespace 配置并校验本地文件与远端内容一致
#   .\tools\51\nacos-config-init.ps1 -Namespace dev     指定 namespace（脚本会幂等创建）
#   .\tools\51\nacos-config-init.ps1 -NacosAddr http://localhost:8848
#
# 说明：
#   · 使用 Nacos 3.x 的 v3 管理 API（v1/v2 在 3.0.3 已 410）。
#   · 默认关闭控制台/管理端鉴权；若以后打开鉴权，传 -AccessToken（脚本以 accessToken query 传递）。
#   · 只发布业务热配置；数据源密码、JWT/签名密钥、AI Key 等仍留在项目根 .env。
#
# 本脚本必须保存为 UTF-8 with BOM（Windows PowerShell 5.1 按 ANSI 解析无 BOM 的中文会出错）。
param(
    [string]$NacosAddr = "http://localhost:8848",
    [string]$Namespace = "dev",
    [string]$Group = "DEFAULT_GROUP",
    [string]$ConfigDir = "",
    [string]$AccessToken = "",
    [switch]$Verify
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
if (-not $ConfigDir) {
    $ConfigDir = Join-Path $root "deploy\nacos\configs\$Namespace"
}
if ($NacosAddr -notmatch '^https?://') {
    $NacosAddr = "http://$NacosAddr"
}
$NacosAddr = $NacosAddr.TrimEnd('/')

function Add-AuthQuery([string]$path) {
    if (-not $AccessToken) { return $path }
    $sep = if ($path.Contains('?')) { '&' } else { '?' }
    return $path + $sep + "accessToken=" + [uri]::EscapeDataString($AccessToken)
}

function Invoke-NacosApi {
    param(
        [ValidateSet('Get', 'Post')][string]$Method,
        [string]$Path,
        [hashtable]$Body = $null
    )
    $uri = $NacosAddr + (Add-AuthQuery $Path)
    if ($Body) {
        # 不能用 -Body @{...}：Windows PowerShell 5.1 会按 ANSI/Latin-1 编码，
        # 中文配置写进 Nacos 后变乱码。这里手动做 UTF-8 URL 编码，再以字节发送。
        $pairs = @()
        foreach ($key in $Body.Keys) {
            $pairs += ([uri]::EscapeDataString([string]$key) + "=" + [uri]::EscapeDataString([string]$Body[$key]))
        }
        $payload = [Text.Encoding]::UTF8.GetBytes(($pairs -join "&"))
        return Invoke-RestMethod -Uri $uri -Method $Method -Body $payload -ContentType 'application/x-www-form-urlencoded' -TimeoutSec 10
    }
    return Invoke-RestMethod -Uri $uri -Method $Method -TimeoutSec 10
}

function Invoke-NacosGetConfig([string]$dataId, [string]$groupName, [string]$namespaceId) {
    $query = "dataId=" + [uri]::EscapeDataString($dataId) +
        "&groupName=" + [uri]::EscapeDataString($groupName) +
        "&namespaceId=" + [uri]::EscapeDataString($namespaceId)
    return Invoke-NacosApi -Method Get -Path ("/nacos/v3/admin/cs/config?" + $query)
}

Write-Host "==> Nacos: $NacosAddr / namespace: $Namespace / group: $Group"

# 1) 幂等创建 namespace
$nsList = Invoke-NacosApi -Method Get -Path "/nacos/v3/admin/core/namespace/list"
if ($nsList.code -ne 0) {
    throw ("查询 namespace 失败: " + ($nsList | ConvertTo-Json -Compress))
}
$existing = @($nsList.data) | Where-Object { $_.namespace -eq $Namespace }
if (-not $existing) {
    $created = Invoke-NacosApi -Method Post -Path "/nacos/v3/admin/core/namespace" -Body @{
        namespaceId   = $Namespace
        namespaceName = $Namespace
        namespaceDesc = "my_cms $Namespace namespace (5.1 Nacos Config)"
    }
    if (-not $created.data) {
        throw ("创建 namespace 失败: " + ($created | ConvertTo-Json -Compress))
    }
    Write-Host "[OK] namespace 已创建: $Namespace"
}
else {
    Write-Host "[SKIP] namespace 已存在: $Namespace"
}

# 2) -Verify：只读校验
if ($Verify) {
    $listQuery = "pageNo=1&pageSize=100&namespaceId=" + [uri]::EscapeDataString($Namespace) +
        "&groupName=" + [uri]::EscapeDataString($Group)
    $list = Invoke-NacosApi -Method Get -Path ("/nacos/v3/admin/cs/config/list?" + $listQuery)
    if ($list.code -ne 0) {
        throw ("查询配置列表失败: " + ($list | ConvertTo-Json -Compress))
    }
    $items = @($list.data.pageItems)
    Write-Host ("[OK] 远端配置数: " + $items.Count)
    foreach ($item in $items) {
        Write-Host ("  - " + $item.dataId + " (type=" + $item.type + ")")
    }

    $files = @(Get-ChildItem -Path $ConfigDir -File | Where-Object { $_.Extension -in @('.yml', '.yaml') } | Sort-Object Name)
    if ($files.Count -gt 0) {
        foreach ($file in $files) {
            $detail = Invoke-NacosGetConfig -dataId $file.Name -groupName $Group -namespaceId $Namespace
            # Nacos v3 的 JSON 响应没有 charset，PowerShell 5.1 会把 content 按 Latin-1
            # 解码成乱码；服务端 md5 是按真实 UTF-8 字节算的，用 md5 对比最可靠。
            $localMd5 = (Get-FileHash -Path $file.FullName -Algorithm MD5).Hash.ToLower()
            $remoteMd5 = ([string]$detail.data.md5).ToLower()
            if ($remoteMd5 -ne $localMd5) {
                throw ("配置内容不一致: " + $file.Name + " (local=" + $localMd5 + ", remote=" + $remoteMd5 + ")")
            }
            Write-Host ("[OK] content md5 一致: " + $file.Name)
        }
    }
    exit 0
}

# 3) 发布
if (-not (Test-Path $ConfigDir)) {
    throw "找不到配置目录: $ConfigDir"
}
$files = @(Get-ChildItem -Path $ConfigDir -File | Where-Object { $_.Extension -in @('.yml', '.yaml') } | Sort-Object Name)
if ($files.Count -eq 0) {
    throw "配置目录没有 .yml/.yaml 文件: $ConfigDir"
}

foreach ($file in $files) {
    $dataId = $file.Name
    $content = [IO.File]::ReadAllText($file.FullName)
    $type = if ($file.Extension -eq '.yaml') { 'yaml' } else { 'yaml' }
    $result = Invoke-NacosApi -Method Post -Path "/nacos/v3/admin/cs/config" -Body @{
        dataId      = $dataId
        groupName   = $Group
        namespaceId = $Namespace
        content     = $content
        type        = $type
        desc        = "5.1 Nacos Config: admin hot-reloadable business settings"
    }
    if (-not $result.data) {
        throw ("发布失败: " + $dataId + " -> " + ($result | ConvertTo-Json -Compress))
    }

    $detail = Invoke-NacosGetConfig -dataId $dataId -groupName $Group -namespaceId $Namespace
    # 同 -Verify：响应 content 可能被 Latin-1 误解码，按服务端 md5 校验 UTF-8 原始字节
    $localMd5 = (Get-FileHash -Path $file.FullName -Algorithm MD5).Hash.ToLower()
    $remoteMd5 = ([string]$detail.data.md5).ToLower()
    if ($remoteMd5 -ne $localMd5) {
        throw ("发布后校验失败: " + $dataId + " (local=" + $localMd5 + ", remote=" + $remoteMd5 + ")")
    }
    Write-Host ("[OK] 已发布并校验: " + $dataId)
}

Write-Host ""
Write-Host "[DONE] 发布完成。控制台: http://localhost:8849/ （namespace: $Namespace）"
