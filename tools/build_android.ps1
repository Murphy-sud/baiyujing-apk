# 一键构建 / 安装白玉京原生 App
# 用法：
#   powershell -ExecutionPolicy Bypass -File tools\build_android.ps1
#   powershell -ExecutionPolicy Bypass -File tools\build_android.ps1 -Install -Mock -Device emulator-5554
#   powershell -ExecutionPolicy Bypass -File tools\build_android.ps1 -GradleHome D:\mcp\gradle-home
param(
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$JavaHome   = $env:JAVA_HOME,
    [string]$Gradle     = "gradle",
    [string]$GradleHome = $env:GRADLE_USER_HOME,
    [switch]$Install,
    [switch]$Mock,
    [string]$Device     = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$android = Join-Path $root "android"

if (-not $AndroidSdk) {
    foreach ($p in @("D:\mcp\android-sdk", "$env:LOCALAPPDATA\Android\Sdk", "C:\Android\Sdk")) {
        if (Test-Path $p) { $AndroidSdk = $p; break }
    }
}
if (-not $JavaHome) {
    foreach ($p in @("D:\mcp\jdk21\jdk-21.0.12.1+1", "C:\Program Files\Android\Android Studio\jbr")) {
        if (Test-Path $p) { $JavaHome = $p; break }
    }
}
if (-not $AndroidSdk -or -not (Test-Path $AndroidSdk)) { throw "找不到 Android SDK，请传 -AndroidSdk [SDK路径]" }
if (-not $JavaHome -or -not (Test-Path $JavaHome)) { throw "找不到 JDK 17+，请传 -JavaHome [JDK路径]" }

$env:JAVA_HOME = $JavaHome
$env:ANDROID_HOME = $AndroidSdk
$env:ANDROID_SDK_ROOT = $AndroidSdk
if ($GradleHome) { $env:GRADLE_USER_HOME = $GradleHome }

$sdkDir = $AndroidSdk -replace "\\", "\\\\"
"sdk.dir=$sdkDir" | Set-Content -Encoding ASCII (Join-Path $android "local.properties")

$gradleCmd = $Gradle
if (-not (Get-Command $Gradle -ErrorAction SilentlyContinue)) {
    $cached = Get-ChildItem "D:\mcp\gradle" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like "gradle-*" } |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if ($cached) { $gradleCmd = Join-Path $cached.FullName "bin\gradle.bat" }
}
if (-not (Test-Path $gradleCmd) -and -not (Get-Command $gradleCmd -ErrorAction SilentlyContinue)) {
    throw "找不到 Gradle，请安装 Gradle 8.7+ 或传 -Gradle [gradle.bat 路径]"
}

Push-Location $android
try {
    & $gradleCmd ":app:assembleDebug" --console=plain
    if ($LASTEXITCODE -ne 0) { throw "构建失败（exit $LASTEXITCODE）" }
} finally {
    Pop-Location
}

$apk = Join-Path $android "app\build\outputs\apk\debug\app-debug.apk"
Write-Host "APK: $apk"

$adb = Join-Path $AndroidSdk "platform-tools\adb.exe"
if ($Install) {
    $target = @()
    if ($Device) { $target = @("-s", $Device) }
    if ($Mock) {
        & $adb @target reverse tcp:8899 tcp:8899 | Out-Null
        Write-Host "已建立 adb reverse：设备 127.0.0.1:8899 -> 本机 Mock"
        Write-Host "请在 App「服务器」里填 http://127.0.0.1:8899"
    }
    & $adb @target install -r $apk
    & $adb @target shell am start -n com.byj.app/.MainActivity
}

