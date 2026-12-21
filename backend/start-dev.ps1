# Loads local .env variables into the current process (without printing values)
# and starts the NAGRIK Spring Boot backend with the dev profile.
$ErrorActionPreference = "Stop"

$envFile = if (Test-Path "$PSScriptRoot\.env") {
    "$PSScriptRoot\.env"
} elseif (Test-Path "$PSScriptRoot\..\.env") {
    "$PSScriptRoot\..\.env"
} else {
    $null
}

if ($envFile) {
    Get-Content $envFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line -split "=", 2
            $key = $parts[0].Trim()
            $val = $parts[1].Trim().Trim('"').Trim("'")
            [System.Environment]::SetEnvironmentVariable($key, $val, "Process")
        }
    }
    Write-Host "Loaded environment variables from $envFile"
} else {
    Write-Host "No .env file found; using existing shell environment variables."
}

$mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
if ($mvnCmd) {
    $mvn = $mvnCmd.Source
} else {
    $wrapperMvn = Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists" -Recurse -Filter "mvn.cmd" -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    if (-not $wrapperMvn) {
        throw "Maven (mvn) not found on PATH or in ~/.m2/wrapper/dists."
    }
    $mvn = $wrapperMvn
}

Set-Location $PSScriptRoot
& $mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
