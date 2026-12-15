# Crea el instalador de Windows. Necesita JDK 25, Maven e Inno Setup 6.
# Uso: .\empaquetar.ps1 [-Maven ruta\mvn.cmd] [-Inno ruta\ISCC.exe] [-Trabajo carpeta]
# Con -SoloPrograma se queda en la carpeta del programa, sin crear el instalador.
param(
    [string]$Jdk = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Java\jdk-25' }),
    [string]$Maven = 'mvn',
    [string]$Inno = (@("${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe", "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe") |
        Sort-Object { -not (Test-Path $_) } | Select-Object -First 1),
    [string]$Trabajo = (Join-Path $env:TEMP 'mi-gimnasio-paquete'),
    [string]$Salida = (Join-Path $PSScriptRoot '..\target\instalador'),
    [switch]$SoloPrograma
)
$ErrorActionPreference = 'Stop'
$nombre = 'Mi Gimnasio'
$env:JAVA_HOME = $Jdk
function Assert-Ok([string]$Paso) { if ($LASTEXITCODE -ne 0) { throw "Fallo: $Paso" } }

if (-not $SoloPrograma -and -not (Test-Path $Inno)) { throw "No se encontro Inno Setup 6 en $Inno" }
# Se trabaja en una copia para no tocar lo que NetBeans tenga compilado o abierto.
if (Test-Path $Trabajo) {
    if (-not (Test-Path (Join-Path $Trabajo 'empaquetado.txt'))) { throw "$Trabajo ya existe y no la creo este guion" }
    Remove-Item $Trabajo -Recurse -Force
}
New-Item -ItemType Directory -Force $Trabajo | Out-Null
$Trabajo = (Resolve-Path $Trabajo).Path
Set-Content (Join-Path $Trabajo 'empaquetado.txt') 'Carpeta temporal de empaquetar.ps1; se puede borrar.'
Copy-Item (Join-Path $PSScriptRoot '..\pom.xml'), (Join-Path $PSScriptRoot '..\src') $Trabajo -Recurse
Push-Location $Trabajo
try {
    $version = ([xml](Get-Content pom.xml -Raw)).project.version
    & $Maven -q -B clean package 'org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies' '-DincludeScope=runtime' '-DoutputDirectory=librerias'
    Assert-Ok 'compilar y probar'
    New-Item -ItemType Directory javafx | Out-Null
    Move-Item librerias\javafx-*-win.jar javafx
    Remove-Item librerias\javafx-*.jar
    Copy-Item "target\escritorio-$version.jar" librerias
    # jdk.localedata: sin ella los meses y dias saldrian en ingles.
    & "$Jdk\bin\jpackage.exe" --type app-image --name $nombre --app-version $version --vendor $nombre `
        --description $nombre --icon (Join-Path $PSScriptRoot 'app.ico') --dest programa `
        --input librerias --main-jar "escritorio-$version.jar" --main-class mx.gestiongym.Inicio `
        --module-path javafx `
        --add-modules 'javafx.controls,javafx.fxml,java.desktop,java.sql,java.net.http,java.logging,java.naming,java.management,jdk.unsupported,jdk.localedata' `
        --jlink-options '--strip-debug --no-man-pages --no-header-files --strip-native-commands --include-locales=es,en' `
        --java-options '--enable-native-access=ALL-UNNAMED,javafx.graphics' --java-options '-Xmx512m'
    Assert-Ok 'jpackage'
    if ($SoloPrograma) { "Programa: $Trabajo\programa\$nombre"; return }
    New-Item -ItemType Directory -Force $Salida | Out-Null
    $Salida = (Resolve-Path $Salida).Path
    & $Inno /Qp "/DVersion=$version" "/DPrograma=$Trabajo\programa\$nombre" "/DSalida=$Salida" (Join-Path $PSScriptRoot 'instalador.iss')
    Assert-Ok 'Inno Setup'
    Get-ChildItem $Salida -Filter *.exe | Select-Object Name, @{ n = 'MB'; e = { [math]::Round($_.Length / 1MB, 1) } }
} finally {
    Pop-Location
}
