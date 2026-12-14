#Requires -Version 5.1
<#
.SYNOPSIS
  Installer moderno Fatturazione PMI per Windows.
.DESCRIPTION
  - Chiede il percorso di installazione (GUI se disponibile)
  - Copia l'applicazione
  - Crea icona sul Desktop e nel menu Start
#>
[CmdletBinding()]
param(
  [string]$InstallDir = "",
  [string]$SourceDir = ""
)

$ErrorActionPreference = "Stop"
$AppName = "FatturazionePMI"
$AppLabel = "Fatturazione PMI"
$Version = "1.0.0"

if (-not $SourceDir) {
  $SourceDir = Join-Path $PSScriptRoot "payload"
}
if (-not (Test-Path (Join-Path $SourceDir "$AppName.exe")) -and -not (Test-Path (Join-Path $SourceDir "bin\$AppName.exe"))) {
  throw "Payload non trovato in $SourceDir. Esegui prima build-windows-payload.ps1 su una macchina Windows."
}

function Choose-Folder([string]$Default) {
  try {
    Add-Type -AssemblyName System.Windows.Forms | Out-Null
    $dialog = New-Object System.Windows.Forms.FolderBrowserDialog
    $dialog.Description = "Scegli la cartella di installazione di $AppLabel"
    $dialog.SelectedPath = $Default
    $dialog.ShowNewFolderButton = $true
    if ($dialog.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
      return $dialog.SelectedPath
    }
  } catch {
    # fallback console
  }
  $answer = Read-Host "Cartella di installazione [$Default]"
  if ([string]::IsNullOrWhiteSpace($answer)) { return $Default }
  return $answer
}

function New-Shortcut([string]$ShortcutPath, [string]$TargetPath, [string]$IconLocation) {
  $shell = New-Object -ComObject WScript.Shell
  $shortcut = $shell.CreateShortcut($ShortcutPath)
  $shortcut.TargetPath = $TargetPath
  $shortcut.WorkingDirectory = Split-Path $TargetPath -Parent
  if ($IconLocation -and (Test-Path $IconLocation)) {
    $shortcut.IconLocation = $IconLocation
  }
  $shortcut.Description = $AppLabel
  $shortcut.Save()
}

$defaultDir = Join-Path ${env:LOCALAPPDATA} $AppName
if (-not $InstallDir) {
  $InstallDir = Choose-Folder $defaultDir
}
$InstallDir = $InstallDir.TrimEnd('\')
if ((Split-Path $InstallDir -Leaf) -ne $AppName) {
  $InstallDir = Join-Path $InstallDir $AppName
}

Write-Host "Installazione in: $InstallDir"
New-Item -ItemType Directory -Force -Path $InstallDir | Out-Null
Copy-Item -Path (Join-Path $SourceDir '*') -Destination $InstallDir -Recurse -Force

$exeCandidates = @(
  (Join-Path $InstallDir "$AppName.exe"),
  (Join-Path $InstallDir "bin\$AppName.exe")
)
$exe = $exeCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $exe) { throw "Eseguibile non trovato dopo la copia." }

$icon = Get-ChildItem -Path $InstallDir -Recurse -Include *.ico,*.png -ErrorAction SilentlyContinue |
  Select-Object -First 1 -ExpandProperty FullName

$desktop = [Environment]::GetFolderPath('Desktop')
$startMenu = Join-Path ([Environment]::GetFolderPath('StartMenu')) "Programs\$AppLabel"
New-Item -ItemType Directory -Force -Path $startMenu | Out-Null

New-Shortcut (Join-Path $desktop "$AppLabel.lnk") $exe $icon
New-Shortcut (Join-Path $startMenu "$AppLabel.lnk") $exe $icon

try {
  Add-Type -AssemblyName PresentationFramework
  [System.Windows.MessageBox]::Show(
    "Installazione completata.`n`nPercorso: $InstallDir`n`nIcona creata sul Desktop e nel menu Start.",
    $AppLabel
  ) | Out-Null
} catch {
  Write-Host "Installazione completata."
  Write-Host "  App:     $exe"
  Write-Host "  Desktop: $(Join-Path $desktop "$AppLabel.lnk")"
}
