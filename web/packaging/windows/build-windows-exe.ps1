#Requires -Version 5.1
<#
.SYNOPSIS
  Compila JAR + installer EXE Windows (jpackage) con DLL VC++ accanto al launcher.
.NOTES
  Senza le DLL in root dell'app-image, su PC senza Visual C++ Redistributable
  compare "VCRUNTIME140.dll / MSVCP140.dll is missing".
#>
[CmdletBinding()]
param(
  [string]$ProjectRoot = "",
  [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"

if (-not $ProjectRoot) {
  $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
}
Set-Location $ProjectRoot

function Find-Tool([string]$Name) {
  $cmd = Get-Command $Name -ErrorAction SilentlyContinue
  if ($cmd) { return $cmd.Source }
  return $null
}

if (-not $env:JAVA_HOME) {
  $portable = Join-Path $ProjectRoot ".tools\java_home.txt"
  if (Test-Path $portable) {
    $env:JAVA_HOME = (Get-Content $portable -Raw).Trim()
  }
}
if ($env:JAVA_HOME) {
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}
$wixTxt = Join-Path $ProjectRoot ".tools\wix_home.txt"
if (Test-Path $wixTxt) {
  $env:PATH = "$((Get-Content $wixTxt -Raw).Trim());$env:PATH"
}

if (-not (Find-Tool "jpackage.exe") -and -not (Find-Tool "jpackage")) {
  throw "jpackage non trovato. Installa JDK 25+ oppure usa .tools/"
}
if (-not (Find-Tool "candle.exe")) {
  Write-Warning "WiX (candle/light) non nel PATH: jpackage --type exe potrebbe fallire."
}

$mvn = Find-Tool "mvn.cmd"
if (-not $mvn) {
  $portableMvn = Join-Path $ProjectRoot ".tools\maven_home.txt"
  if (Test-Path $portableMvn) {
    $mvnHome = (Get-Content $portableMvn -Raw).Trim()
    $mvn = Join-Path $mvnHome "bin\mvn.cmd"
  }
}
if (-not $mvn -or -not (Test-Path $mvn)) {
  throw "Maven non trovato."
}

Write-Host "==> mvn package"
& $mvn --batch-mode package
if ($LASTEXITCODE -ne 0) { throw "Maven package fallito ($LASTEXITCODE)" }

$distInput = Join-Path $ProjectRoot "dist\input"
$payloadRoot = Join-Path $ProjectRoot "web\packaging\windows\payload"
$distWin = Join-Path $ProjectRoot "dist\windows"
$outDir = Join-Path $ProjectRoot "web\pacchetto windows"
$outExe = Join-Path $outDir "FatturazionePMI-Setup-$Version.exe"

New-Item -ItemType Directory -Force -Path $distInput, $payloadRoot, $distWin, $outDir | Out-Null
Copy-Item (Join-Path $ProjectRoot "target\fatturazione.jar") $distInput -Force

if (Test-Path (Join-Path $payloadRoot "FatturazionePMI")) {
  Remove-Item (Join-Path $payloadRoot "FatturazionePMI") -Recurse -Force
}

Write-Host "==> jpackage app-image"
jpackage `
  --name FatturazionePMI `
  --app-version $Version `
  --input $distInput `
  --main-jar fatturazione.jar `
  --main-class com.pmi.fatture.Main `
  --type app-image `
  --icon (Join-Path $ProjectRoot "src\main\resources\app-icon.ico") `
  --dest $payloadRoot
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image fallito ($LASTEXITCODE)" }

$app = Join-Path $payloadRoot "FatturazionePMI"
$bin = Join-Path $app "runtime\bin"
$dlls = @("vcruntime140.dll", "vcruntime140_1.dll", "msvcp140.dll", "ucrtbase.dll")
foreach ($dll in $dlls) {
  $src = Join-Path $bin $dll
  if (-not (Test-Path $src)) { throw "DLL mancante nel runtime: $src" }
  Copy-Item $src (Join-Path $app $dll) -Force
  Write-Host "  + $dll (accanto al launcher)"
}

Get-ChildItem $distWin -Filter "*.exe" -ErrorAction SilentlyContinue | Remove-Item -Force

Write-Host "==> jpackage exe (da app-image corretta)"
jpackage `
  --type exe `
  --app-image $app `
  --app-version $Version `
  --win-dir-chooser `
  --win-menu `
  --win-shortcut `
  --win-menu-group "Fatturazione PMI" `
  --dest $distWin
if ($LASTEXITCODE -ne 0) { throw "jpackage exe fallito ($LASTEXITCODE)" }

$built = Get-ChildItem $distWin -Filter "*.exe" | Select-Object -First 1
if (-not $built) { throw "Nessun EXE prodotto" }

Get-ChildItem $outDir -Filter "*.exe" -ErrorAction SilentlyContinue | Remove-Item -Force
Copy-Item $built.FullName $outExe -Force
Write-Host "==> Pronto: $outExe ($($built.Length) bytes)"
