# 模块依赖扫描（阶段 1 的度量工具）
#
# 用途：量化"跨模块耦合"，给阶段 1 的每个任务提供改进前后的对比数字。
# 用法（项目根目录）： .\tools\module-deps.ps1
#
# 输出三类指标：
#   ① 跨模块 Mapper 直接依赖 —— 阶段 1 的目标是降到 0
#      （服务只能访问自己域的表，要别人的数据必须走 Service / Feign）
#   ② 非 api 模块反向依赖 api —— 目标 0
#      （api 是最外层 BFF，任何业务模块都不该 import 它）
#   ③ 跨模块 entity 泄漏 —— 阶段 1.5 要治的
#      （跨模块方法签名不该传 entity，只传 DTO/VO）

$ErrorActionPreference = "Stop"
$base = Join-Path $PSScriptRoot "..\backend\cms-admin\src\main\java\org\example\cmsadmin\modules"
$base = (Resolve-Path $base).Path

$mapperViolations = New-Object System.Collections.ArrayList
$apiDep           = New-Object System.Collections.ArrayList
$entityLeak       = New-Object System.Collections.ArrayList
$allCross         = New-Object System.Collections.ArrayList

Get-ChildItem $base -Recurse -File -Filter *.java | ForEach-Object {
    $text = [System.IO.File]::ReadAllText($_.FullName, [System.Text.Encoding]::UTF8)
    $rel  = $_.FullName.Replace("$base\", "")
    $from = ($rel.Split("\"))[0]
    $file = $_.Name

    # ① Mapper / ③ Entity 跨模块 import
    foreach ($m in [regex]::Matches($text, 'import org\.example\.cmsadmin\.modules\.([a-z_]+)\.(mapper|entity)\.([A-Za-z_0-9]+);')) {
        $to = $m.Groups[1].Value
        $kind = $m.Groups[2].Value
        if ($to -ne $from) {
            $rec = [PSCustomObject]@{ From = $from; To = $to; Class = $m.Groups[3].Value; File = $rel }
            if ($kind -eq "mapper") { [void]$mapperViolations.Add($rec) } else { [void]$entityLeak.Add($rec) }
        }
    }

    # ② 反向依赖 api
    if ($from -ne "api" -and $text -match 'import org\.example\.cmsadmin\.modules\.api\.') {
        [void]$apiDep.Add([PSCustomObject]@{ From = $from; File = $rel })
    }

    # 全部跨模块 import（宽口径，只看趋势）
    foreach ($m in [regex]::Matches($text, 'import org\.example\.cmsadmin\.modules\.([a-z_]+)\.')) {
        if ($m.Groups[1].Value -ne $from) {
            [void]$allCross.Add([PSCustomObject]@{ From = $from; To = $m.Groups[1].Value; File = $file })
        }
    }
}

function Show-Grouped($rows, $label) {
    Write-Host ""
    Write-Host "$label" -ForegroundColor Cyan
    $rows | Group-Object { "$($_.From) -> $($_.To)" } | Sort-Object Count -Descending | ForEach-Object {
        "  {0,-40} {1,3} 处" -f $_.Name, $_.Count
    }
}

Write-Host "==================================================" -ForegroundColor Yellow
Write-Host " 模块依赖扫描结果" -ForegroundColor Yellow
Write-Host "==================================================" -ForegroundColor Yellow

Write-Host ""
Write-Host ("全部跨模块 import : {0} 处（{1} 个文件）" -f $allCross.Count, ($allCross.File | Sort-Object -Unique).Count)
Write-Host ("① 跨模块 Mapper   : {0} 处   ← 阶段 1 目标 0" -f $mapperViolations.Count) -ForegroundColor Green
Write-Host ("② 反向依赖 api    : {0} 处   ← 目标 0" -f $apiDep.Count) -ForegroundColor Green
Write-Host ("③ 跨模块 entity   : {0} 处   ← 阶段 1.5 处理" -f $entityLeak.Count) -ForegroundColor Green

Show-Grouped $mapperViolations "① 跨模块 Mapper 依赖（按方向）"
if ($apiDep.Count -gt 0) {
    Write-Host "`n② 反向依赖 api 的文件：" -ForegroundColor Cyan
    $apiDep | ForEach-Object { "  {0,-12} {1}" -f $_.From, $_.File }
}
Show-Grouped $entityLeak "③ 跨模块 entity 依赖（按方向）"

Write-Host ""
Write-Host "提示：这三个数字可以在每个阶段任务前后各跑一次，作为改进证据。" -ForegroundColor DarkGray
