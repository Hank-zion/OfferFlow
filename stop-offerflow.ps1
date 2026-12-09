$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$work = Join-Path $root 'work'
$pidFile = Join-Path $work 'offerflow.pid'

if (-not (Test-Path $pidFile)) {
    Write-Host '没有找到运行中的 OfferFlow。'
    return
}

$rawPid = (Get-Content $pidFile -Raw).Trim()
if ($rawPid -notmatch '^\d+$') {
    Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
    Write-Host 'PID 文件无效，已清理。'
    return
}

$backendPid = [int]$rawPid
$process = Get-Process -Id $backendPid -ErrorAction SilentlyContinue
if ($null -eq $process) {
    Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
    Write-Host 'OfferFlow 进程已经退出。'
    return
}

if ($process.ProcessName -ne 'java') {
    Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
    Write-Host "PID $backendPid 当前不是 Java 进程，已跳过停止操作并清理 PID 文件。"
    return
}

& taskkill /PID $backendPid /T /F | Out-Null
Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
Write-Host "OfferFlow 已停止（PID $backendPid）。"
