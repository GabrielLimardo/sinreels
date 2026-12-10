# Compila SinReels y ejecuta los tests. Versiones: "full" (tu móvil) y "play" (Google Play).
# Uso: powershell -ExecutionPolicy Bypass -File .\build.ps1 [tareas...]
$Tasks = if ($args.Count -gt 0) { $args } else { @("testFullDebugUnitTest", ":app:assembleFullDebug") }
Set-Location $PSScriptRoot
$t = $Tasks -join " "
cmd /c "cd /d `"$PSScriptRoot`" && .\gradlew.bat $t --console=plain > build.log 2>&1"
$code = $LASTEXITCODE
Get-Content build.log -Tail 30
"BUILD_EXIT=$code" | Out-File -Append -Encoding ascii build.log
Write-Host "BUILD_EXIT=$code"
