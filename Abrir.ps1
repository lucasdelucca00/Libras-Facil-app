param([switch]$Recompilar, [switch]$Servidor, [string]$DnsServer = '',
    [ValidateSet('swiftshader','host','swangle','auto')][string]$Renderizador = 'swiftshader')
$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $workspace '.android-tooling'
$env:ANDROID_HOME = Join-Path $tools 'sdk'
$env:ANDROID_USER_HOME = Join-Path $tools 'android-user'
$env:ANDROID_AVD_HOME = Join-Path $tools 'avd'
$env:GRADLE_USER_HOME = Join-Path $tools 'gradle'
if (Test-Path 'C:\Program Files\Java\jdk-21.0.10') { $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$emulator = Join-Path $env:ANDROID_HOME 'emulator\emulator.exe'
$variant = if ($Servidor) { 'debug' } else { 'demo' }
$task = if ($Servidor) { 'assembleDebug' } else { 'assembleDemo' }
$apk = Join-Path $PSScriptRoot "app\build\outputs\apk\$variant\app-$variant.apk"
$serial = 'emulator-5556'
if (!(Test-Path $adb)) { throw 'SDK local nao encontrado. Abra o projeto no Android Studio ou configure o SDK em .android-tooling.' }
if ($Recompilar -or !(Test-Path $apk)) {
    & "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot $task --console=plain --no-daemon
    if ($LASTEXITCODE -ne 0) { throw 'Falha na compilacao.' }
}
& $adb start-server
$devices = & $adb devices
if (!($devices -match "^$serial\s+device")) {
    if ($devices -match "^$serial\s+") { throw 'O emulador ainda esta iniciando. Aguarde e tente novamente.' }
    $emulatorArgs = @('-avd','LibrasFacil_API36','-port','5556','-gpu',$Renderizador,'-memory','2048','-cores','2','-no-snapshot','-no-boot-anim','-no-audio','-camera-back','none','-camera-front','none')
    if ($DnsServer) { $emulatorArgs += @('-dns-server', $DnsServer) }
    Start-Process -FilePath $emulator -ArgumentList $emulatorArgs -WindowStyle Normal -RedirectStandardOutput "$tools\final-emulator.log" -RedirectStandardError "$tools\final-emulator-error.log" | Out-Null
} else {
    $name = & $adb -s $serial emu avd name
    if ($name -notcontains 'LibrasFacil_API36') { throw 'A porta 5556 esta sendo usada por outro emulador.' }
}
$ready = $false
$prevErr = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
for ($i = 0; $i -lt 120; $i++) {
    $boot = & $adb -s $serial shell getprop sys.boot_completed 2>$null
    if ($boot -match '^1') { $ready = $true; break }
    Start-Sleep -Seconds 3
}
$ErrorActionPreference = $prevErr
if (!$ready) { throw 'O Android nao terminou de iniciar. Consulte os logs em .android-tooling.' }
& $adb -s $serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'Falha ao instalar APK.' }
& $adb -s $serial shell am start -n br.edu.librasfacil.finalapp/.ui.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'Falha ao abrir o aplicativo.' }
Write-Output "Libras Facil - Projeto Final aberto ($variant)."
