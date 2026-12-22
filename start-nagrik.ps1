# NAGRIK — Persistent Local Launcher (PostgreSQL + Spring Boot + Next.js)
# Starts independent processes that stay running after the shell/agent finishes.
# Avoids duplicate instances and never prints secrets or modifies existing data.
$ErrorActionPreference = "Stop"

$RootDir = $PSScriptRoot
$BackendJar = "$RootDir\backend\target\nagrik-backend-0.1.0-SNAPSHOT.jar"
$BackendEnv = "$RootDir\backend\.env"
$FrontendDir = "$RootDir\frontend"

function Test-TcpPort([string]$HostName, [int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $client.Connect($HostName, $Port)
        return $true
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

# 1. Spring Boot Backend (port 8080)
if (Test-TcpPort "127.0.0.1" 8080) {
    Write-Host "[OK] Backend already listening on port 8080"
} else {
    if (-not (Test-Path $BackendJar)) {
        throw "Backend JAR not found at $BackendJar"
    }
    $backendScript = "$env:LOCALAPPDATA\NAGRIK\run-backend.ps1"
    New-Item -ItemType Directory -Force -Path "$env:LOCALAPPDATA\NAGRIK" | Out-Null
    @"
`$ErrorActionPreference = 'Stop'
if (Test-Path '$BackendEnv') {
  Get-Content '$BackendEnv' | ForEach-Object {
    `$line = `$_.Trim()
    if (`$line -and -not `$line.StartsWith('#') -and `$line.Contains('=')) {
      `$parts = `$line -split '=', 2
      `$key = `$parts[0].Trim()
      `$val = `$parts[1].Trim().Trim('"').Trim("'")
      [System.Environment]::SetEnvironmentVariable(`$key, `$val, 'Process')
    }
  }
}
Set-Location '$RootDir\backend'
java -jar '$BackendJar' --spring.profiles.active=dev --server.port=8080
"@ | Set-Content -Path $backendScript -Encoding UTF8

    Write-Host "[START] Starting Spring Boot backend on port 8080 ..."
    Start-Process -FilePath "powershell.exe" -ArgumentList "-NoExit", "-ExecutionPolicy", "Bypass", "-File", "`"$backendScript`"" -WindowStyle Minimized
    for ($i = 0; $i -lt 40; $i++) {
        Start-Sleep -Seconds 1
        try {
            $h = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health" -TimeoutSec 2
            if ($h.status -eq "UP") { break }
        } catch {}
    }
    if (-not (Test-TcpPort "127.0.0.1" 8080)) {
        throw "Backend did not open port 8080 within 40 seconds."
    }
    Write-Host "[OK] Backend UP on http://localhost:8080"
}

# 2. Next.js Frontend (port 3000)
if (Test-TcpPort "127.0.0.1" 3000) {
    Write-Host "[OK] Frontend already listening on port 3000"
} else {
    Write-Host "[START] Starting Next.js frontend on port 3000 ..."
    Start-Process -FilePath "powershell.exe" -ArgumentList "-NoExit", "-Command", "Set-Location '$FrontendDir'; npm run dev" -WindowStyle Minimized
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if (Test-TcpPort "127.0.0.1" 3000) { break }
    }
    if (-not (Test-TcpPort "127.0.0.1" 3000)) {
        throw "Frontend did not open port 3000 within 30 seconds."
    }
    Write-Host "[OK] Frontend listening on http://localhost:3000"
}

# 3. Verify live endpoints
$health = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health" -TimeoutSec 5
Write-Host "[HEALTH] $($health | ConvertTo-Json -Compress)"
foreach ($route in @("/", "/journey", "/admin")) {
    $resp = Invoke-WebRequest -Uri "http://localhost:3000$route" -UseBasicParsing -TimeoutSec 15
    Write-Host "[FRONTEND] $route -> HTTP $($resp.StatusCode)"
}
Write-Host "[READY] NAGRIK is running at http://localhost:3000/journey and http://localhost:3000/admin"
