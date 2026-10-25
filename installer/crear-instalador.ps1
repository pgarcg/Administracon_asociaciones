<#
  Crea el paquete de instalacion de "Control de Asociaciones y Clubs" para Windows.

  Genera en .\dist\ :
    ControlAsociaciones\                  aplicacion portable (incluye su propio Java, no hace falta instalar nada)
    ControlAsociaciones-portable.zip      la misma carpeta comprimida, lista para entregar
    ControlAsociaciones-<version>.exe     instalador clasico (solo si WiX Toolset 3.x o 4+ esta instalado)

  Requisitos para construir (no para usar): JDK 21+ con jpackage y Maven (en el PATH, con la variable MVN_CMD o, si no, el mvnw.cmd incluido).
  Uso:   powershell -ExecutionPolicy Bypass -File installer\crear-instalador.ps1
#>
param(
    [string]$Version = '1.0.0',
    [switch]$SinInstalador
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
Set-Location $raiz

$nombre = 'ControlAsociaciones'
$dist = Join-Path $raiz 'dist'
$entrada = Join-Path $raiz 'target\jpackage-input'

# --- herramientas
$mvn = if ($env:MVN_CMD) { $env:MVN_CMD } elseif (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { Join-Path $raiz 'mvnw.cmd' }
$jpackage = if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\jpackage.exe")) { "$env:JAVA_HOME\bin\jpackage.exe" } else { 'jpackage' }
foreach ($h in @($jpackage)) {
    if (-not (Get-Command $h -ErrorAction SilentlyContinue)) { throw "No se encuentra '$h'. Instala un JDK 21+ o define JAVA_HOME." }
}

# --- 1. compilar y reunir dependencias (target\*.jar y target\lib)
Write-Host '== Compilando =='
& $mvn -B -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw 'Fallo la compilacion con Maven.' }

# --- 2. carpeta de entrada de jpackage: jar de la aplicacion + librerias de Windows
if (Test-Path $entrada) { Remove-Item $entrada -Recurse -Force }
New-Item -ItemType Directory $entrada | Out-Null
$jar = Get-ChildItem (Join-Path $raiz 'target') -Filter 'control-asociaciones-clubs-*.jar' |
    Where-Object { $_.Name -notmatch 'sources|javadoc' } | Select-Object -First 1
Copy-Item $jar.FullName $entrada
Get-ChildItem (Join-Path $raiz 'target\lib') -Filter '*.jar' |
    Where-Object { $_.Name -notmatch '^javafx-' -or $_.Name -match '-win\.jar$' } |
    Copy-Item -Destination $entrada

# --- 3. aplicacion portable (app-image)
if (Test-Path $dist) { Remove-Item $dist -Recurse -Force }
New-Item -ItemType Directory $dist | Out-Null

$comun = @(
    '--input', $entrada,
    '--name', $nombre,
    '--main-jar', $jar.Name,
    '--main-class', 'com.asociaciones.Launcher',
    '--app-version', $Version,
    '--vendor', 'Control de Asociaciones y Clubs',
    '--description', 'Gestion de socios, capital, facturas y loterias de asociaciones y clubs',
    '--add-modules', 'java.base,java.sql,java.desktop,java.logging,java.naming,java.xml,java.scripting,java.prefs,java.management,jdk.unsupported,jdk.xml.dom',
    '--java-options', '--enable-native-access=ALL-UNNAMED',
    '--dest', $dist
)
if (Test-Path (Join-Path $PSScriptRoot 'icono.ico')) { $comun += @('--icon', (Join-Path $PSScriptRoot 'icono.ico')) }

Write-Host '== Creando aplicacion portable =='
& $jpackage --type app-image @comun
if ($LASTEXITCODE -ne 0) { throw 'jpackage (app-image) fallo.' }
Compress-Archive -Path (Join-Path $dist $nombre) -DestinationPath (Join-Path $dist "$nombre-portable.zip")

# --- 4. instalador .exe (necesita WiX)
$hayWix = (Get-Command 'wix' -ErrorAction SilentlyContinue) -or (Get-Command 'candle' -ErrorAction SilentlyContinue)
if ($SinInstalador) {
    Write-Host 'Instalador omitido (-SinInstalador).'
} elseif (-not $hayWix) {
    Write-Warning 'WiX Toolset no esta instalado: se omite el .exe instalador. Instalalo (https://wixtoolset.org) y repite para generarlo.'
} else {
    Write-Host '== Creando instalador .exe =='
    & $jpackage --type exe @comun --win-menu --win-shortcut --win-dir-chooser --win-per-user-install --win-menu-group $nombre
    if ($LASTEXITCODE -ne 0) { throw 'jpackage (exe) fallo.' }
}

Write-Host ''
Write-Host 'Listo. Contenido de dist\:'
Get-ChildItem $dist | ForEach-Object { '{0,-45} {1,8:N1} MB' -f $_.Name, ($(if ($_.PSIsContainer) { (Get-ChildItem $_.FullName -Recurse -File | Measure-Object Length -Sum).Sum } else { $_.Length }) / 1MB) }

