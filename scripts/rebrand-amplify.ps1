# Rebrands UI-facing strings from Mystify -> Amplify while preserving internal crate names,
# mystify: URIs, data_dir compatibility, MYSTIFY_* env vars, and upstream LICENSE/NOTICE credits.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot

$files = @(
  'crates\mystify\src\autostart.rs',
  'crates\mystify\src\chrome.rs',
  'crates\mystify\src\connect\mod.rs',
  'crates\mystify\src\crash.rs',
  'crates\mystify\src\debug_info.rs',
  'crates\mystify\src\discord.rs',
  'crates\mystify\src\equalizer.rs',
  'crates\mystify\src\links.rs',
  'crates\mystify\src\listening\picture.rs',
  'crates\mystify\src\local_fixer\lookup.rs',
  'crates\mystify\src\local_foryou\mod.rs',
  'crates\mystify\src\media.rs',
  'crates\mystify\src\menubar.rs',
  'crates\mystify\src\menus\dialogs.rs',
  'crates\mystify\src\now_playing.rs',
  'crates\mystify\src\pages.rs',
  'crates\mystify\src\pages\artwork.rs',
  'crates\mystify\src\session.rs',
  'crates\mystify\src\settings.rs',
  'crates\mystify\src\setup.rs',
  'crates\mystify\src\setup\install.rs',
  'crates\mystify\src\shell.rs',
  'crates\mystify\src\skin.rs',
  'crates\mystify\src\stage.rs',
  'crates\mystify\src\themes.rs',
  'crates\mystify\src\themes\editor.rs',
  'crates\mystify\src\themes\files.rs',
  'crates\mystify\src\tray.rs',
  'crates\mystify-core\src\lyrics.rs',
  'crates\mystify-core\src\jam.rs'
)

foreach ($rel in $files) {
  $path = Join-Path $root $rel
  if (-not (Test-Path $path)) { continue }
  $text = [IO.File]::ReadAllText($path)
  $orig = $text
  # Preserve upstream PlayPlay / license / repository attribution URLs
  $text = $text -replace 'https://github\.com/Angelydapeely56/Mystify/blob/main/', '__UPSTREAM_BLOB__'
  $text = $text -replace 'https://github\.com/Angelydapeely56/Mystify/discussions', '__UPSTREAM_DISC__'
  $text = $text -replace 'https://github\.com/Angelydapeely56/Mystify', 'https://github.com/akshit552/Amplify'
  # Preserve struct/type identifiers that are Rust symbols
  $text = $text -replace '\bstruct MystifyLogger\b', '__STRUCT_LOGGER__'
  $text = $text -replace '\bimpl log::Log for MystifyLogger\b', '__IMPL_LOGGER__'
  $text = $text -replace '\bstatic LOGGER: MystifyLogger = MystifyLogger;\b', '__STATIC_LOGGER__'
  $text = $text -replace '\bMystifyConfig\b', '__MYSTIFY_CFG__'
  # Replace visible branding strings
  $text = $text -replace 'Mystify\.exe', 'Amplify.exe'
  $text = $text -replace 'Mystify\.lnk', 'Amplify.lnk'
  $text = $text -replace 'Mystify\.spotify', 'Amplify.spotify'
  $text = $text -replace 'Mystify\.Setup\.v1', 'Amplify.Setup.v1'
  $text = $text -replace 'Programs\\Mystify', 'Programs\Amplify'
  $text = $text -replace 'Uninstall\\Mystify', 'Uninstall\Amplify'
  $text = $text -replace 'Search Mystify', 'Search Amplify'
  $text = $text -replace 'About Mystify', 'About Amplify'
  $text = $text -replace 'Uninstall Mystify', 'Uninstall Amplify'
  $text = $text -replace 'Install Mystify', 'Install Amplify'
  $text = $text -replace 'Reinstall Mystify', 'Reinstall Amplify'
  $text = $text -replace 'Mystify Setup', 'Amplify Setup'
  $text = $text -replace 'Mystify updated', 'Amplify updated'
  $text = $text -replace 'Default \(Mystify\)', 'Default (Amplify)'
  $text = $text -replace 'Check for newer Mystify releases', 'Check for newer Amplify releases'
  $text = $text -replace 'Open Spotify links in Mystify', 'Open Spotify links in Amplify'
  $text = $text -replace 'Launch Mystify on Windows startup', 'Launch Amplify on Windows startup'
  $text = $text -replace 'Choose Mystify\.', 'Choose Amplify.'
  $text = $text -replace 'Hide Mystify', 'Hide Amplify'
  $text = $text -replace 'Show Mystify', 'Show Amplify'
  $text = $text -replace 'Quit Mystify', 'Quit Amplify'
  $text = $text -replace 'Play on Mystify', 'Play on Amplify'
  $text = $text -replace 'control Mystify', 'control Amplify'
  $text = $text -replace 'minimize the Mystify', 'minimize the Amplify'
  $text = $text -replace 'quits Mystify', 'quits Amplify'
  $text = $text -replace 'Mystify keeps playing', 'Amplify keeps playing'
  $text = $text -replace 'Mystify layout', 'Amplify layout'
  $text = $text -replace 'Mystify opens', 'Amplify opens'
  $text = $text -replace 'Mystify is ', 'Amplify is '
  $text = $text -replace 'Mystify \{version\}', 'Amplify {version}'
  $text = $text -replace 'Mystify\u2019s', "Amplify$([char]0x2019)s"
  $text = $text -replace "Mystify's", "Amplify's"
  $text = $text -replace 'Mystify/', 'Amplify/'
  $text = $text -replace 'Mystify \u2014', "Amplify $([char]0x2014)"
  $text = $text -replace 'const NAME: &str = "Mystify";', 'const NAME: &str = "Amplify";'
  $text = $text -replace '"Mystify"', '"Amplify"'
  $text = $text -replace 'Removing Mystify', 'Removing Amplify'
  $text = $text -replace 'Installing Mystify', 'Installing Amplify'
  $text = $text -replace 'start Mystify', 'start Amplify'
  $text = $text -replace 'Download Mystify', 'Download Amplify'
  $text = $text -replace 'open Mystify', 'open Amplify'
  $text = $text -replace 'different Mystify', 'different Amplify'
  $text = $text -replace 'Win64; x64\) Mystify', 'Win64; x64) Amplify'
  $text = $text -replace 'x64\) Mystify', 'x64) Amplify'
  $text = $text -replace '=== Mystify Debug Log ===', '=== Amplify Debug Log ==='
  $text = $text -replace '=== Mystify Session Log ===', '=== Amplify Session Log ==='
  $text = $text -replace '\*\*Mystify\*\*', '**Amplify**'
  # Restore preserved tokens
  $text = $text -replace '__UPSTREAM_BLOB__', 'https://github.com/Angelydapeely56/Mystify/blob/main/'
  $text = $text -replace '__UPSTREAM_DISC__', 'https://github.com/Angelydapeely56/Mystify/discussions'
  $text = $text -replace '__STRUCT_LOGGER__', 'struct MystifyLogger'
  $text = $text -replace '__IMPL_LOGGER__', 'impl log::Log for MystifyLogger'
  $text = $text -replace '__STATIC_LOGGER__', 'static LOGGER: MystifyLogger = MystifyLogger;'
  $text = $text -replace '__MYSTIFY_CFG__', 'MystifyConfig'
  if ($text -ne $orig) {
    [IO.File]::WriteAllText($path, $text)
    Write-Output "Rebranded: $rel"
  }
}

# Update RELEASE_NOTES.md header and download names
$rnPath = Join-Path $root 'RELEASE_NOTES.md'
if (Test-Path $rnPath) {
  $rn = [IO.File]::ReadAllText($rnPath)
  $rn = $rn -replace '^# Mystify ', '# Amplify '
  $rn = $rn -replace 'Mystify-(\d+\.\d+\.\d+)-Setup\.exe', 'Amplify-$1-Setup.exe'
  $rn = $rn -replace 'Mystify-(\d+\.\d+\.\d+)-Portable\.exe', 'Amplify-$1-Portable.exe'
  $rn = $rn -replace 'Install Mystify on Windows', 'Install Amplify on Windows'
  $rn = $rn -replace 'Run Mystify without installing', 'Run Amplify without installing'
  $rn = $rn -replace 'Mystify layout', 'Amplify layout'
  [IO.File]::WriteAllText($rnPath, $rn)
  Write-Output "Rebranded: RELEASE_NOTES.md"
}
# Update i18n JSON value strings safely (Mystify -> Amplify in translated UI text)
Get-ChildItem (Join-Path $root 'crates\mystify\src\i18n') -Filter '*.json' | ForEach-Object {
  $j = [IO.File]::ReadAllText($_.FullName)
  $j2 = $j -replace 'Mystify', 'Amplify'
  if ($j2 -ne $j) {
    [IO.File]::WriteAllText($_.FullName, $j2)
  }
}
Write-Output "Rebranded i18n catalogs."
