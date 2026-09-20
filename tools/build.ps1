param([string[]]$Tasks = @('assembleDebug', ':core:test'))
$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME) {
    $candidate = 'C:\Users\denye\Projects\jarvis-ai\.tools\jdk\jdk-17.0.20.1+1'
    if (Test-Path "$candidate\bin\java.exe") { $env:JAVA_HOME = $candidate }
}
if (-not $env:ANDROID_HOME) {
    $candidate = 'C:\Users\denye\Projects\jarvis-ai\.tools\android-sdk'
    if (Test-Path "$candidate\platforms") { $env:ANDROID_HOME = $candidate }
}
& "$PSScriptRoot\..\gradlew.bat" @Tasks --console=plain
exit $LASTEXITCODE
