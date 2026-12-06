#Requires -Version 5.1
<#
  演示翻车 30 秒复位：清空 App 数据 → 重装 → 重新定位 → 拉起
  用法：.\scripts\reset-demo.ps1
  注意：会清掉本地账号/评价/收藏，重开后需在「我的」点一次「生成演示数据」。
#>
param()

$ErrorActionPreference = 'Stop'

$Sdk     = 'D:\develop\Android\Sdk'
$Adb     = Join-Path $Sdk 'platform-tools\adb.exe'
$Project = 'D:\develop\lalmore'
$Apk     = Join-Path $Project 'app\build\outputs\apk\debug\app-debug.apk'
$Pkg     = 'com.lalmore.toiletfinder'
$Serial  = 'emulator-5554'
$DemoLat = '24.823550'
$DemoLng = '102.853628'

function Write-Step([string]$msg) { Write-Host "==> $msg" -ForegroundColor Cyan }
function Write-Ok([string]$msg)   { Write-Host "    $msg" -ForegroundColor Green }

$devices = & $Adb devices
if ($devices -notmatch "$Serial\s+device") {
    throw "设备 $Serial 不在线，请先运行 scripts\start-demo.ps1"
}

Write-Step '强制停止 App'
& $Adb -s $Serial shell am force-stop $Pkg | Out-Null

Write-Step '清空 App 数据（数据库 / SharedPreferences）'
& $Adb -s $Serial shell pm clear $Pkg | Out-Null
Write-Ok '已清空'

if (Test-Path $Apk) {
    Write-Step '重新安装 APK'
    $install = & $Adb -s $Serial install -r $Apk 2>&1
    $installText = ($install | Out-String)
    if ($installText -notmatch 'Success') { throw "安装失败：$installText" }
    Write-Ok '安装成功'
} else {
    Write-Host "    APK 不存在，跳过安装：$Apk" -ForegroundColor Yellow
}

Write-Step '重新授权 + 定位'
& $Adb -s $Serial shell pm grant $Pkg android.permission.ACCESS_FINE_LOCATION 2>$null
& $Adb -s $Serial shell pm grant $Pkg android.permission.ACCESS_COARSE_LOCATION 2>$null
& $Adb -s $Serial emu geo fix $DemoLng $DemoLat | Out-Null
Write-Ok "geo fix $DemoLng $DemoLat"

Write-Step '拉起 App'
& $Adb -s $Serial shell am start -n "$Pkg/.MainActivity" | Out-Null

Write-Host ''
Write-Host '复位完成。请到「我的」点一次「生成演示数据」，约 2 秒恢复完整演示态。' -ForegroundColor Green

