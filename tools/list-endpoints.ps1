# List all HTTP endpoints of the backend (Controller mappings -> URL).
#
# Why this exists: I guessed wrong endpoint paths four times
# (version rollback, upload twice, my-articles). Each miss yields
# NoResourceFoundException wrapped as code:500 by the global handler,
# which looks like a server bug. Run this before calling an endpoint.
#
# Usage:
#   .\tools\list-endpoints.ps1                # all
#   .\tools\list-endpoints.ps1 article        # url or method name contains "article"

param(
    [string]$Filter = ""
)

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$controllerDir = Join-Path $root "backend\cms-admin\src\main\java\org\example\cmsadmin\modules"

$rows = New-Object System.Collections.ArrayList
$files = Get-ChildItem $controllerDir -Recurse -Filter *Controller.java

foreach ($file in $files) {
    $rel = $file.FullName.Substring($controllerDir.Length + 1)
    $mod = ($rel -split "\\")[0]
    $text = [System.IO.File]::ReadAllText($file.FullName, [System.Text.Encoding]::UTF8)
    $lines = $text -split "`r?`n"

    $basePath = ""
    foreach ($line in $lines) {
        if ($line -match '^\s*@RequestMapping\("([^"]*)"') {
            $basePath = $Matches[1]
            break
        }
    }

    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match '^\s*@(Get|Post|Put|Delete|Patch)Mapping(\("([^"]*)"\))?') {
            $verb = $Matches[1].ToUpper()
            $sub = ""
            if ($Matches[3]) { $sub = $Matches[3] }
            $url = $basePath + $sub
            $url = $url -replace '//', '/'

            $codeName = "?"
            for ($j = $i + 1; $j -lt [Math]::Min($i + 8, $lines.Count); $j++) {
                if ($lines[$j] -match "public\s+[\w<>,\[\]\. ]+\s+(\w+)\s*\(") {
                    $codeName = $Matches[1]
                    break
                }
            }

            [void]$rows.Add([PSCustomObject]@{
                Verb   = $verb
                Url    = $url
                Code   = $codeName
                Module = $mod
                File   = $file.Name
            })
        }
    }
}

$output = $rows
if ($Filter -ne "") {
    $output = $rows | Where-Object { $_.Url -match $Filter -or $_.Code -match $Filter }
}

Write-Output ("Total: " + $output.Count + " endpoints")
Write-Output ""
foreach ($r in ($output | Sort-Object Url)) {
    $line = "  " + $r.Verb.PadRight(7) + $r.Url.PadRight(46) + $r.Code.PadRight(26) + $r.File
    Write-Output $line
}
