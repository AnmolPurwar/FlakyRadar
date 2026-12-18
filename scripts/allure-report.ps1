# Builds a local, single-file Allure report from the last e2e run and opens it.
#
# Usage (from the repo root):   powershell -ExecutionPolicy Bypass -File scripts\allure-report.ps1
# Needs: JDK 21, and the Allure 2 CLI in C:\dev\tools\allure (override with -AllureHome).
#
# The Allure 2 report embeds a Google Analytics tag; this script removes it so opening the report
# doesn't contact Google. (CI uses its own Allure publishing step; see Phase 2.)

param(
    [string]$AllureHome = 'C:\dev\tools\allure',
    [switch]$NoOpen
)

$ErrorActionPreference = 'Stop'
$repo    = Split-Path -Parent $PSScriptRoot
$results = Join-Path $repo 'e2e-tests\target\allure-results'
$report  = Join-Path $repo 'e2e-tests\target\allure-report'

if (-not (Test-Path $results)) { throw "No results at $results. Run the tests first: .\mvnw.cmd test -pl e2e-tests" }

& (Join-Path $AllureHome 'bin\allure.bat') generate --single-file --clean $results -o $report
if ($LASTEXITCODE -ne 0) { throw "allure generate failed ($LASTEXITCODE)" }

# Remove the analytics <script> blocks (the external gtag loader and the inline gtag(...) config)
$index = Join-Path $report 'index.html'
$html  = [IO.File]::ReadAllText($index)
$html  = [regex]::Replace($html, '<script async src="https://www\.googletagmanager\.com/[^"]*"></script>', '')
$html  = [regex]::Replace($html, '(?s)<script>\s*window\.dataLayer.*?</script>', '')
[IO.File]::WriteAllText($index, $html, (New-Object Text.UTF8Encoding $false))

if ($html -match 'googletagmanager|gtag\(') { throw 'Analytics block still present; the report format may have changed' }
Write-Host "Report: $index (analytics removed)"
if (-not $NoOpen) { Start-Process $index }
