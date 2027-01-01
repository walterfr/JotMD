# Gera os manifestos do winget (schema 1.28) para uma versão já publicada no GitHub
# Releases e valida com `winget validate`. Não baixa o MSI: URL e SHA256 vêm da API
# (`gh release view --json assets`, campo digest).
#
# Uso:  pwsh scripts/winget-manifest.ps1 -Version 0.7.1
# Saída: winget/manifests/w/walterfr/JotMD/<versão>/ (pronto para o PR em microsoft/winget-pkgs)
param([Parameter(Mandatory)][string]$Version)
$ErrorActionPreference = 'Stop'

$id = 'walterfr.JotMD'
$repo = 'walterfr/JotMD'
$msiName = "jotmd-windows-$Version.msi"

$release = gh release view "v$Version" --repo $repo --json assets,publishedAt | ConvertFrom-Json
$asset = $release.assets | Where-Object name -eq $msiName
if (-not $asset) { throw "Asset $msiName não encontrado no release v$Version." }
if ($asset.digest -notmatch '^sha256:([0-9a-f]{64})$') { throw "Digest SHA256 ausente para $msiName." }
$sha = $Matches[1].ToUpper()
$date = ([datetime]$release.publishedAt).ToString('yyyy-MM-dd')

$dir = "winget/manifests/w/walterfr/JotMD/$Version"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$header = '# Created with scripts/winget-manifest.ps1'
function Get-SchemaLine($type) { "# yaml-language-server: `$schema=https://aka.ms/winget-manifest.$type.1.28.0.schema.json" }

@"
$header
$(Get-SchemaLine 'version')
PackageIdentifier: $id
PackageVersion: $Version
DefaultLocale: en-US
ManifestType: version
ManifestVersion: 1.28.0
"@ | Set-Content -Encoding utf8NoBOM "$dir/$id.yaml"

@"
$header
$(Get-SchemaLine 'installer')
PackageIdentifier: $id
PackageVersion: $Version
InstallerType: wix
Scope: machine
UpgradeBehavior: install
FileExtensions:
- markdown
- md
ReleaseDate: $date
Installers:
- Architecture: x64
  InstallerUrl: $($asset.url)
  InstallerSha256: $sha
ManifestType: installer
ManifestVersion: 1.28.0
"@ | Set-Content -Encoding utf8NoBOM "$dir/$id.installer.yaml"

@"
$header
$(Get-SchemaLine 'defaultLocale')
PackageIdentifier: $id
PackageVersion: $Version
PackageLocale: en-US
Publisher: walterfr
PublisherUrl: https://github.com/walterfr
PublisherSupportUrl: https://github.com/walterfr/JotMD/issues
Author: Walter Rebouças
PackageName: JotMD
PackageUrl: https://github.com/walterfr/JotMD
License: MIT
LicenseUrl: https://github.com/walterfr/JotMD/blob/main/LICENSE
ShortDescription: A simple Markdown way.
Description: |-
  JotMD is a native Markdown editor with a Typora-like experience: what you type is
  rendered in place, block by block, with no preview pane. Headings, lists, tasks,
  tables, highlighted code, math, footnotes, wikilinks, tags, full-text search,
  Typora keyboard shortcuts, read mode, 5 themes, HTML/PDF export and
  HTML/DOCX/EPUB import. Saves your file byte for byte.
Tags:
- editor
- markdown
- notes
- typora
- writing
ReleaseNotesUrl: https://github.com/walterfr/JotMD/releases/tag/v$Version
ManifestType: defaultLocale
ManifestVersion: 1.28.0
"@ | Set-Content -Encoding utf8NoBOM "$dir/$id.locale.en-US.yaml"

winget validate --manifest $dir
Write-Host "Manifestos em $dir"
