<#
.SYNOPSIS
  Windows wrapper for the perf CLI (node <app>/src/load/node/perf.ts; core/node/cli/main.ts for help). Accepts PowerShell-style switches and passes them on:
  -Env stage -> --env stage, -SkipFlows a,b -> --skip-flows a,b, -Apply -> --apply. Logic lives in the Node CLI only.

.DESCRIPTION
  framework-load is the engine only. The app's load setup (definition, profiles, suites, flows, fixtures, adapter) lives
  in its Maven module: tenants/<tenant>/src/load/<app> when the tenant is one module (tenants/<tenant>/pom.xml), else tenants/<tenant>/<tenant>-<app>/src/load. Hosts, secrets, endpoint paths and SQL come from
  the Java side of the same module (request header names belong to the app's load code): the wrapper first runs its exports through the Maven reactor (config of -Env plus the
  contracts), points the CLI at them (EXPORTS_DIR) and deletes the exported config (it holds secrets) when the command ends.
  Every command except help requires -Tenant, -App, -Env and -Profile (the use case: src/load/profiles/<name>.json);
  `run` also -Level. There are no defaults.

.EXAMPLE
  .\perf.ps1 gates -Tenant acme -App shop -Env stage -Profile shop-mix
  .\perf.ps1 plan -Tenant acme -App shop -Env stage -Profile shop-mix -Level L1
  .\perf.ps1 run -Tenant acme -App shop -Env mock -Profile shop-mix -Level L0          # offline, starts the mock itself
  .\perf.ps1 run -Tenant acme -App shop -Env stage -Profile shop-mix -Level L0
  .\perf.ps1 help
#>
$ErrorActionPreference = 'Stop'
$cli = Join-Path $PSScriptRoot 'core\node\cli\main.ts'
$repoRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')

# Turns the arguments into CLI words (kebab-cased switches) and remembers the switch values the wrapper itself needs
$named = @{}
$out = New-Object System.Collections.Generic.List[string]
# PowerShell hands an unquoted list (-Ids 74,75) over as an array; the CLI expects it comma-separated
function Join-Arg($value) { if ($value -is [array]) { ($value | ForEach-Object { [string]$_ }) -join ',' } else { [string]$value } }
for ($i = 0; $i -lt $args.Count; $i++) {
  $s = Join-Arg $args[$i]
  if ($s -match '^-([A-Za-z][A-Za-z0-9]*)$') {
    $name = $Matches[1]
    $hasValue = ($i + 1) -lt $args.Count -and -not ((Join-Arg $args[$i + 1]) -match '^-[A-Za-z]')
    if ($hasValue) { $named[$name] = Join-Arg $args[$i + 1] }
    $kebab = ($name -creplace '([a-z0-9])([A-Z])', '$1-$2').ToLower()
    $out.Add("--$kebab")
  } else {
    $out.Add($s)
  }
}
$command = if ($out.Count -gt 0) { $out[0] } else { '' }

$exportedConfig = $null
if ($command -and $command -ne 'help') {
  $needed = if ($command -eq 'run') { @('Tenant', 'App', 'Env', 'Profile', 'Level') } else { @('Tenant', 'App', 'Env', 'Profile') }
  $missing = $needed | Where-Object { -not $named[$_] }
  if ($missing) {
    throw "perf $command needs -$($missing -join ', -'): there are no defaults. Example: .\perf.ps1 $command -Tenant acme -App shop -Env stage -Profile shop-mix$(if ($command -eq 'run') { ' -Level L0' })"
  }
  $tenant = $named['Tenant']; $app = $named['App']
  if ($tenant -cnotmatch '^[a-z][a-z0-9-]{0,31}$' -or $app -cnotmatch '^[a-z][a-z0-9-]{0,31}$') { throw "invalid -Tenant/-App '$tenant'/'$app' (a lower-case letter, then lower-case letters, digits or hyphens)" }
  # Same rule as core/node/infra/app-layout.ts: a tenant with its own pom.xml is one module for all its apps
  if (Test-Path (Join-Path $repoRoot "tenants/$tenant/pom.xml")) {
    $module = "tenants/$tenant"; $loadDir = "$module/src/load/$app"
  } else {
    $module = "tenants/$tenant/$tenant-$app"; $loadDir = "$module/src/load"
  }
  $cli = Join-Path $repoRoot "$loadDir\node\perf.ts"
  if (-not (Test-Path $cli)) {
    throw "$loadDir has no load setup (node/perf.ts). Start from framework/framework-load/templates/app-load."
  }
  # A config.json left by an interrupted run holds secrets and would be read as a live environment: remove it first
  Get-ChildItem (Join-Path $repoRoot "$module\target\exports") -Filter config.json -Recurse -ErrorAction SilentlyContinue | Remove-Item -Force
  $mvnArgs = @('-B', '-o', '-q', '-pl', $module, '-am', 'process-test-classes', '-Pexport-config,export-contracts', '-Dframework.skipTests', "-Dexport.app=$app", "-Dexport.env=$($named['Env'])", '-Dexport.mode=api')
  Write-Host "[perf] Java exports: mvn $($mvnArgs -join ' ')"
  Push-Location $repoRoot
  try {
    $ErrorActionPreference = 'Continue'
    & mvn @mvnArgs 2>&1 | Where-Object { "$_" -match '\[export\]|ERROR' } | ForEach-Object { Write-Host "$_" }
    $mvnExit = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
  } finally { Pop-Location }
  if ($mvnExit -ne 0) { throw "The Java export failed (exit $mvnExit); nothing was sent." }
  $env:EXPORTS_DIR = Join-Path $repoRoot "$module\target\exports"
  $exportedConfig = Join-Path $env:EXPORTS_DIR "$tenant-$app-$($named['Env'])\config.json"
}

try {
  # The CLI logs progress to stderr; with 'Stop' PowerShell would turn the first stderr line into a terminating error
  $ErrorActionPreference = 'Continue'
  & node $cli @out
  $code = $LASTEXITCODE
} finally {
  if ($exportedConfig -and (Test-Path $exportedConfig)) {
    Remove-Item $exportedConfig -Force
    Write-Host "[perf] deleted $exportedConfig (it holds resolved secrets)"
  }
}
exit $code
