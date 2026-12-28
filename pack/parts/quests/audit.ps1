param(
  [Parameter(Mandatory=$true)][string]$ModDir,
  [Parameter(Mandatory=$true)][string]$DevArgs,
  [string]$Java = "java",
  [switch]$Probe
)
$ErrorActionPreference = 'Stop'
# The normal ForgeGradle development classpath includes one mapped Minecraft jar.
# For release libraries, use the corresponding SRG file from that same build.
$paths = (Get-Content -LiteralPath $DevArgs)[-1].Trim('"').Split(';')
$paths[0] = $paths[0].Replace('_mapped_official_1.20.1/','/').Replace('_mapped_official_1.20.1\','\').Replace('_mapped_official_1.20.1.jar','-srg.jar')
if (-not (Test-Path -LiteralPath $paths[0])) {throw 'Missing ForgeGradle SRG jar'}
foreach($pattern in @('ftb-library-forge-2001.2.10.jar','ftb-quests-forge-2001.4.14.jar')) {
    $item=Get-Item -LiteralPath (Join-Path $ModDir $pattern)
    $paths += $item.FullName
}
$logConfig=([System.Uri]::new((Join-Path $PSScriptRoot 'log4j2-audit.xml'))).AbsoluteUri
$javaArgs=@('-Dfile.encoding=UTF-8',"-Dlog4j.configurationFile=$logConfig",'-cp',($paths -join ';'),(Join-Path $PSScriptRoot 'FTBReadAudit.java'))
if (-not $Probe) {
    $javaArgs += (Join-Path $PSScriptRoot 'overrides/config/ftbquests/quests')
    $javaArgs += (Join-Path $PSScriptRoot 'overrides/kubejs/data/underneathtime/advancements/line')
}
Push-Location -LiteralPath $PSScriptRoot
try {
    & $Java @javaArgs
    if ($LASTEXITCODE -ne 0) { throw "FTB parser audit returned $LASTEXITCODE" }
} finally {
    Pop-Location
}
