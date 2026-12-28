$ErrorActionPreference = 'Stop'
$version = '3.9.12'
$distributionRoot = Join-Path $env:USERPROFILE ".m2\wrapper\dists\shoes-store\$version"
$mavenHome = Join-Path $distributionRoot "apache-maven-$version"
$mavenCmd = Join-Path $mavenHome 'bin\mvn.cmd'
if (Test-Path -LiteralPath $mavenCmd) { exit 0 }
New-Item -ItemType Directory -Force -Path $distributionRoot | Out-Null
$archive = Join-Path $distributionRoot 'maven.zip'
$uri = "https://archive.apache.org/dist/maven/maven-3/$version/binaries/apache-maven-$version-bin.zip"
Invoke-WebRequest -Uri $uri -OutFile $archive
Expand-Archive -LiteralPath $archive -DestinationPath $distributionRoot -Force
Remove-Item -LiteralPath $archive -Force
if (-not (Test-Path -LiteralPath $mavenCmd)) { throw "Maven $version did not install correctly." }
