param([string]$Task = "bootRun")
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# Load local configuration without printing credentials. External environment variables also work.
if (Test-Path -LiteralPath ".env") {
    foreach ($taskLine in Get-Content -LiteralPath ".env") {
        if ($taskLine -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
            $taskName = $Matches[1]
            $taskValue = $Matches[2].Trim()
            if (($taskValue.StartsWith('"') -and $taskValue.EndsWith('"')) -or
                ($taskValue.StartsWith("'") -and $taskValue.EndsWith("'"))) {
                $taskValue = $taskValue.Substring(1, $taskValue.Length - 2)
            }
            [Environment]::SetEnvironmentVariable($taskName, $taskValue, "Process")
        }
    }
}

if ($Task -eq "bootRun") {
    foreach ($taskName in @("DB_URL", "DB_USERNAME")) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($taskName, "Process"))) {
            throw "$taskName is missing. Copy backend/.env.example to backend/.env and configure MariaDB."
        }
    }
    if (-not $env:DB_URL.StartsWith("jdbc:mariadb://")) {
        throw "DB_URL must start with jdbc:mariadb://."
    }
}

& .\gradlew.bat $Task --console=plain
exit $LASTEXITCODE
