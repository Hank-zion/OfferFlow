[CmdletBinding()]
param(
    [switch]$Rebuild,
    [switch]$NoBrowser,
    [int]$Port = 8080
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'
$work = Join-Path $root 'work'
$appUrl = "http://127.0.0.1:$Port/"
$healthUrl = "http://127.0.0.1:$Port/api/health"
$logFile = Join-Path $work 'offerflow-backend.log'
$errorLogFile = Join-Path $work 'offerflow-backend.err.log'
$pidFile = Join-Path $work 'offerflow.pid'

New-Item -ItemType Directory -Force -Path $work | Out-Null

function Test-Health {
    try {
        $response = Invoke-WebRequest -Uri $healthUrl -UseBasicParsing -TimeoutSec 2
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

function Find-Jar {
    $target = Join-Path $backend 'target'
    if (-not (Test-Path $target)) { return $null }
    return Get-ChildItem -Path $target -Filter 'offerflow-api-*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notlike '*.original' } |
        Sort-Object LastWriteTimeUtc -Descending |
        Select-Object -First 1
}

function Assert-Command($name, $hint) {
    if (-not (Get-Command $name -ErrorAction SilentlyContinue)) {
        throw "未找到 $name。$hint"
    }
}

function Find-Java {
    $command = Get-Command 'java' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw '请安装 Java 17 并配置 PATH。'
    }
    $source = $command.Source
    if (-not $source) { $source = $command.Path }

    # The javapath shim is a short-lived launcher; prefer the real JDK java.exe so the PID we
    # record (and later stop) belongs to the server process itself.
    try {
        $settings = & $source -XshowSettings:properties -version 2>&1
        $homeLine = $settings | Select-String -Pattern '^\s*java\.home\s*=\s*(.+)$' | Select-Object -First 1
        if ($homeLine) {
            $javaHome = $homeLine.Matches[0].Groups[1].Value.Trim()
            $candidate = Join-Path $javaHome 'bin\java.exe'
            if (Test-Path $candidate) { return $candidate }
        }
    } catch {
        # Fall back to the java command that is on PATH.
    }
    return $source
}

function Remove-DuplicateEnvironmentVariables {
    # PowerShell 5.1's Start-Process throws when the environment contains names that differ only
    # by case (for example NO_PROXY and no_proxy). Keep one of each for the child process.
    $names = @([Environment]::GetEnvironmentVariables().Keys)
    $seen = @{}
    foreach ($name in $names) {
        $key = $name.ToLowerInvariant()
        if ($seen.ContainsKey($key)) {
            [Environment]::SetEnvironmentVariable($name, $null, 'Process')
        } else {
            $seen[$key] = $name
        }
    }
}

function Test-SourcesNewerThan($jar) {
    $watchPaths = @(
        (Join-Path $backend 'src'),
        (Join-Path $backend 'pom.xml'),
        (Join-Path $frontend 'src'),
        (Join-Path $frontend 'public'),
        (Join-Path $frontend 'index.html'),
        (Join-Path $frontend 'vite.config.ts'),
        (Join-Path $frontend 'package.json'),
        (Join-Path $frontend 'package-lock.json')
    )
    foreach ($path in $watchPaths) {
        if (-not (Test-Path $path)) { continue }
        $item = Get-Item $path
        if ($item.PSIsContainer) {
            $newer = Get-ChildItem -Path $path -Recurse -File -ErrorAction SilentlyContinue |
                Where-Object { $_.LastWriteTimeUtc -gt $jar.LastWriteTimeUtc } |
                Select-Object -First 1
        } elseif ($item.LastWriteTimeUtc -gt $jar.LastWriteTimeUtc) {
            $newer = $item
        } else {
            $newer = $null
        }
        if ($null -ne $newer) { return $true }
    }
    return $false
}

if (Test-Health) {
    Write-Host "OfferFlow 已经在运行：$appUrl"
    if (-not $NoBrowser) {
        Remove-DuplicateEnvironmentVariables
        Start-Process $appUrl
    }
    return
}

$occupied = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue
if ($occupied) {
    throw "端口 $Port 已被其他程序占用。请先关闭占用程序，或使用 .\start-offerflow.cmd -Port 8081。"
}

$jar = Find-Jar
$needsBuild = $Rebuild -or ($null -eq $jar)
if (-not $needsBuild) {
    $needsBuild = Test-SourcesNewerThan $jar
}

if ($needsBuild) {
    Write-Host '首次启动或检测到源码更新，正在构建 OfferFlow（约 1 分钟）...'
    Assert-Command 'npm' '请安装 Node.js 24+ 后重新打开终端。'
    Assert-Command 'mvn' '请安装 Maven 3.9+ 并配置 PATH。'
    Assert-Command 'java' '请安装 Java 17 并配置 PATH。'

    Push-Location $frontend
    try {
        if (-not (Test-Path 'node_modules')) {
            Write-Host '安装前端依赖...'
            & npm ci
            if ($LASTEXITCODE -ne 0) { throw 'npm ci 失败，请检查网络或 Node.js 安装。' }
        }
        Write-Host '构建前端...'
        & npm run build
        if ($LASTEXITCODE -ne 0) { throw '前端构建失败。' }
    } finally {
        Pop-Location
    }

    Push-Location $backend
    try {
        $repo = Join-Path $root 'work\maven-repository'
        $mavenArgs = @()
        if (Test-Path $repo) { $mavenArgs += "-Dmaven.repo.local=$repo" }
        $mavenArgs += @('-DskipTests', 'clean', 'package', '-Pwith-frontend')
        Write-Host '打包后端（内含前端页面）...'
        & mvn @mavenArgs
        if ($LASTEXITCODE -ne 0) { throw '后端打包失败。' }
    } finally {
        Pop-Location
    }

    $jar = Find-Jar
    if ($null -eq $jar) { throw '打包完成后没有找到 jar 文件。' }
}

Assert-Command 'java' '请安装 Java 17 并配置 PATH。'
$javaExe = Find-Java
New-Item -ItemType Directory -Force -Path (Join-Path $backend 'data') | Out-Null
Remove-Item $logFile, $errorLogFile -Force -ErrorAction SilentlyContinue

Remove-DuplicateEnvironmentVariables

$javaArgs = @(
    '-Dfile.encoding=UTF-8',
    '-jar',
    "`"$($jar.FullName)`"",
    '--spring.profiles.active=local',
    "--server.port=$Port"
)

Write-Host "正在启动 OfferFlow（数据目录：$backend\data）..."
$process = Start-Process -FilePath $javaExe `
    -ArgumentList $javaArgs `
    -WorkingDirectory $backend `
    -WindowStyle Hidden `
    -PassThru `
    -RedirectStandardOutput $logFile `
    -RedirectStandardError $errorLogFile

$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    if (Test-Health) { $ready = $true; break }
    if ($process.HasExited) { break }
    Start-Sleep -Seconds 1
}

if (-not $ready) {
    if ($process.HasExited) {
        Write-Host '后端进程已退出，最后的日志：'
        Get-Content $logFile -Tail 40 -ErrorAction SilentlyContinue
        Get-Content $errorLogFile -Tail 20 -ErrorAction SilentlyContinue
    } else {
        Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
    throw 'OfferFlow 启动失败。请查看 work\offerflow-backend.log。'
}

$serverPid = $process.Id
$listener = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener -and $listener.OwningProcess) {
    $serverPid = [int]$listener.OwningProcess
}
Set-Content -Path $pidFile -Value $serverPid -Encoding ASCII

if (-not $NoBrowser) {
    try {
        Start-Process $appUrl
    } catch {
        Write-Host "无法自动打开浏览器，请手动访问 $appUrl"
    }
}

Write-Host ''
Write-Host "OfferFlow 已启动：$appUrl"
Write-Host "数据文件：$backend\data\offerflow.mv.db"
Write-Host "运行日志：$logFile"
Write-Host '停止：双击 stop-offerflow.cmd，或运行 .\stop-offerflow.cmd'
