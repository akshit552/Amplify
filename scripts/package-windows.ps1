# Builds Amplify-Setup.exe, Uninstall Amplify.exe, Amplify-Portable.exe,
# versioned copies matching updater.rs, and SHA256SUMS.txt into "Final release\".
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$out = New-Item -ItemType Directory -Force -Path (Join-Path $root 'Final release')
$csc = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
$wpf = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\WPF'
if (-not (Test-Path $csc)) { throw "Missing .NET 4.8 C# compiler: $csc" }

# Read version from Cargo.toml
$cargoToml = Get-Content (Join-Path $root 'Cargo.toml') -Raw
if ($cargoToml -match '(?m)^version\s*=\s*"([^"]+)"') {
    $version = $Matches[1]
} else {
    $version = '0.10.6'
}

$ico = Join-Path $root 'assets\amplify.ico'
$png = Join-Path $root 'assets\logo-256.png'
$manifest = Join-Path $root 'packaging\windows\amplify.manifest'
$src = Join-Path $root 'scripts\AmplifySetup.cs'
$uninst = Join-Path $out 'Uninstall Amplify.exe'
$setupVer = Join-Path $out "Amplify-$version-Setup.exe"
$portableVer = Join-Path $out "Amplify-$version-Portable.exe"
$refs = @(
    '/reference:System.dll',
    '/reference:System.Core.dll',
    '/reference:System.IO.Compression.dll',
    '/reference:System.IO.Compression.FileSystem.dll',
    '/reference:System.Xaml.dll',
    "/reference:$wpf\WindowsBase.dll",
    "/reference:$wpf\PresentationCore.dll",
    "/reference:$wpf\PresentationFramework.dll"
)

# Clean stale versioned exes from previous builds
Get-ChildItem $out -Filter 'Amplify-*-*.exe' -ErrorAction SilentlyContinue | Remove-Item -Force

# 1. Build Uninstall Amplify.exe
& $csc /nologo /target:winexe /optimize+ /define:UNINSTALLER `
    "/out:$uninst" "/win32icon:$ico" "/win32manifest:$manifest" `
    "/resource:$png,amplify.png" @refs $src
if ($LASTEXITCODE -ne 0) { throw "Failed to compile Uninstall Amplify.exe" }

# 2. Package target\release\Amplify.exe + Uninstall Amplify.exe as payload.zip
$payloadArgs = @()
$tempPayload = $null
$releaseExe = Join-Path $root 'target\release\Amplify.exe'
if (Test-Path $releaseExe) {
    $stage = Join-Path $env:TEMP ("amplify-stage-" + [Guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Force -Path $stage | Out-Null
    Copy-Item $releaseExe (Join-Path $stage 'Amplify.exe') -Force
    Copy-Item $uninst (Join-Path $stage 'Uninstall Amplify.exe') -Force
    $tempPayload = Join-Path $env:TEMP 'amplify-payload.zip'
    if (Test-Path $tempPayload) { Remove-Item $tempPayload -Force }
    Compress-Archive -Path "$stage\*" -DestinationPath $tempPayload -CompressionLevel Optimal
    Remove-Item $stage -Recurse -Force
    $payloadArgs = @("/resource:$tempPayload,payload.zip")
    Copy-Item $releaseExe $portableVer -Force
}

# 3. Build Amplify-<version>-Setup.exe
& $csc /nologo /target:winexe /optimize+ `
    "/out:$setupVer" "/win32icon:$ico" "/win32manifest:$manifest" `
    "/resource:$png,amplify.png" @payloadArgs @refs $src
if ($LASTEXITCODE -ne 0) { throw "Failed to compile $setupVer" }

if ($tempPayload -and (Test-Path $tempPayload)) { Remove-Item $tempPayload -Force }

# Remove old unversioned duplicates if present
foreach ($old in @('Amplify-Setup.exe','Amplify-Portable.exe')) {
    $p = Join-Path $out $old
    if (Test-Path $p) { Remove-Item $p -Force }
}

# 4. Write SHA256SUMS.txt
$files = Get-ChildItem $out -Filter '*.exe' | Sort-Object Name
$sums = $files | ForEach-Object { "$((Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower())  $($_.Name)" }
[IO.File]::WriteAllText((Join-Path $out 'SHA256SUMS.txt'), ($sums -join "`n") + "`n")
$files | Select-Object Name, Length
