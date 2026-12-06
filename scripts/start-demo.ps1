#Requires -Version 5.1
<#
  一键启动「附近厕所」课堂演示环境
  用法：
    .\scripts\start-demo.ps1              # 启动模拟器 + 安装现有 APK + 定位 + 打开 App
    .\scripts\start-demo.ps1 -Rebuild     # 先重新构建再启动
    .\scripts\start-demo.ps1 -NoInstall   # 只启动模拟器

  设计要点：
  - 永远 -no-snapshot 冷启动，绕开可能损坏的 default_boot 快照
  - GPU 固定 swiftshader_indirect，不依赖宿主显卡驱动
  - 每一步都有超时，不会无限卡住
#>
param(
    [switch]$Rebuild,
    [switch]$NoInstall
)

$ErrorActionPreference = 'Stop'

$Sdk      = 'D:\develop\Android\Sdk'
$Adb      = Join-Path $Sdk 'platform-tools\adb.exe'
$Emulator = Join-Path $Sdk 'emulator\emulator.exe'
$Project  = 'D:\develop\lalmore'
$Apk      = Join-Path $Project 'app\build\outputs\apk\debug\app-debug.apk'
$Avd      = 'toilet_demo'
$Pkg      = 'com.lalmore.toiletfinder'
$Serial   = 'emulator-5554'
$DemoLat  = '24.823550'
$DemoLng  = '102.853628'

function Write-Step([string]$msg) { Write-Host "==> $msg" -ForegroundColor Cyan }
function Write-Ok([string]$msg)   { Write-Host "    $msg" -ForegroundColor Green }
function Write-Warn([string]$msg) { Write-Host "    $msg" -ForegroundColor Yellow }

if (-not (Test-Path $Adb))      { throw "找不到 adb：$Adb" }
if (-not (Test-Path $Emulator)) { throw "找不到 emulator：$Emulator" }

if ($Rebuild) {
    Write-Step '重新构建 APK'
    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-17.0.19'
    Push-Location $Project
    & 'D:\develop\gradle-8.9\bin\gradle.bat' assembleDebug --console=plain -q
    Pop-Location
    Write-Ok '构建完成'
}

Write-Step '清理残留模拟器进程'
Get-Process emulator, qemu-system-x86_64 -ErrorAction SilentlyContinue |
    Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 2

Write-Step "冷启动模拟器 $Avd（不加载快照）"
Start-Process -FilePath $Emulator -ArgumentList @(
    '-avd', $Avd,
    '-no-snapshot',
    '-no-boot-anim',
    '-gpu', 'swiftshader_indirect'
)

& $Adb start-server | Out-Null
$deadline = (Get-Date).AddSeconds(240)

Write-Step '等待设备上线'
$online = $false
while ((Get-Date) -lt $deadline) {
    $devices = & $Adb devices
    if ($devices -match "$Serial\s+device") { $online = $true; break }
    Start-Sleep -Seconds 3
}
if (-not $online) {
    throw '模拟器 240 秒内未上线。可尝试删除 ~/.android/avd/toilet_demo.avd 后重建 AVD。'
}
Write-Ok "$Serial 已上线"

Write-Step '等待系统开机完成'
$booted = $false
while ((Get-Date) -lt $deadline) {
    $boot = (& $Adb -s $Serial shell getprop sys.boot_completed 2>$null) -join ''
    if ($boot.Trim() -eq '1') { $booted = $true; break }
    Start-Sleep -Seconds 3
}
if (-not $booted) { throw '系统 240 秒内未完成开机。' }
Write-Ok 'sys.boot_completed=1'

if (-not $NoInstall) {
    if (-not (Test-Path $Apk)) { throw "APK 不存在：$Apk（加 -Rebuild 重新构建）" }
    Write-Step '安装 APK'
    $install = & $Adb -s $Serial install -r $Apk 2>&1
    $installText = ($install | Out-String)
    if ($installText -notmatch 'Success') { throw "安装失败：$installText" }
    Write-Ok '安装成功'
}

Write-Step '授予定位权限 + 注入昆明坐标'
& $Adb -s $Serial shell pm grant $Pkg android.permission.ACCESS_FINE_LOCATION 2>$null
& $Adb -s $Serial shell pm grant $Pkg android.permission.ACCESS_COARSE_LOCATION 2>$null
& $Adb -s $Serial emu geo fix $DemoLng $DemoLat | Out-Null
Write-Ok "geo fix $DemoLng $DemoLat（经度在前）"

Write-Step '启动 App'
& $Adb -s $Serial shell am start -n "$Pkg/.MainActivity" | Out-Null
Start-Sleep -Seconds 3
$focus = (& $Adb -s $Serial shell "dumpsys window | grep mCurrentFocus") -join ''
if ($focus -match 'toiletfinder') { Write-Ok 'App 已在前台' } else { Write-Warn "当前焦点：$focus" }

Write-Host ''
Write-Host '演示环境就绪。' -ForegroundColor Green
Write-Host '提示：首次安装或清过数据时，请到「我的」点一次「生成演示数据（测试账号+随机评价）」。' -ForegroundColor Yellow

