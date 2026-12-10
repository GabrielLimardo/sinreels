# Espera a que el emulador arranque y ejecuta las pruebas e2e mostrando el progreso.
# Guarda la salida en e2e.log. Uso: powershell -ExecutionPolicy Bypass -File .\scripts\run-e2e.ps1
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
# Solo el emulador: nunca el móvil real aunque esté conectado (instala apps falsas).
$env:ANDROID_SERIAL = "emulator-5554"
Write-Host "Esperando al emulador..."
& $adb wait-for-device
while ((& $adb shell getprop sys.boot_completed) -ne "1") { Start-Sleep 3 }
Write-Host "Emulador listo. Ejecutando pruebas (unos 8-10 min)..."
& "C:\Program Files\Git\bin\bash.exe" -c "bash scripts/e2e.sh 2>&1 | grep --line-buffered -vE 'null root node|Broken pipe|find service' | tee e2e.log"
Write-Host "Terminado. Resultado completo en e2e.log"
