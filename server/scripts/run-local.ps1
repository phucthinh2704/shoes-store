$ErrorActionPreference = 'Stop'
$projectRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$envPath = Join-Path $projectRoot '.env'
if (-not (Test-Path -LiteralPath $envPath)) { throw 'Copy .env.example to the project root .env and fill the values first.' }
Get-Content -LiteralPath $envPath -Encoding UTF8 | ForEach-Object {
  if ($_ -match '^\s*([^#=\s]+)\s*=\s*(.*)$') {
    $key = $Matches[1]
    $value = $Matches[2].Trim().Trim('"').Trim("'")
    [Environment]::SetEnvironmentVariable($key, $value, 'Process')
  }
}
& (Join-Path $PSScriptRoot '..\mvnw.cmd') spring-boot:run
exit $LASTEXITCODE
