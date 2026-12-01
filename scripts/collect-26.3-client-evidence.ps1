[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^(skill-client|viking040)-[A-Za-z0-9-]+$')][string]$RunId,
    [string]$ControllerWorkspace = 'D:\AI-Workshop\60_Infrastructure\desktop-ms-xamanfjjoqzl'
)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$connect = Join-Path $ControllerWorkspace 'scripts\connect-desktop.ps1'
& (Join-Path $ControllerWorkspace 'scripts\test-desktop-connection.ps1')
$report = "D:\Artifacts-Terminal\Reports\EchoWarrior\$RunId"
$game = "D:\Games-Terminal\EchoWarrior\$RunId"
$remoteArchive = "$report-client-evidence.zip"
$workerText = @"
`$ErrorActionPreference = 'Stop'
`$status = Get-Content -LiteralPath '$report\client-status.json' -Raw | ConvertFrom-Json
if (`$status.state -notin @('passed','failed')) { throw 'Client evidence is not final yet' }
if (-not (Test-Path -LiteralPath '$remoteArchive')) {
    `$evidence = '$report\runtime-evidence'
    New-Item -ItemType Directory -Path `$evidence -Force | Out-Null
    `$sourceRoot = 'D:\Workspace-Terminal\EchoWarrior'
    `$snapshot = if (`$status.source) { Get-Item -LiteralPath `$status.source } else { Get-Item -LiteralPath (Join-Path `$sourceRoot '$RunId') }
    if (`$snapshot.Parent.FullName -ne `$sourceRoot) {throw 'Unexpected client snapshot path'}
    Copy-Item -LiteralPath (Join-Path `$snapshot.FullName 'foxy-source-manifest.json') -Destination `$evidence
    foreach (`$case in Get-ChildItem -LiteralPath '$game' -Directory) {
        if (`$case.Name -notmatch '^(1\.20\.1|1\.21\.1|26\.1\.2|26\.3)-(fabric|neoforge|forge)-smoke$') {continue}
        `$loader = if ('$RunId' -like 'skill-client-*' -and `$Matches[1] -eq '26.3') {`$Matches[2]} else {`$case.Name -replace '-smoke$',''}
        `$instance = `$case.FullName
        foreach (`$name in @('report.json','logs\latest.log')) {
            `$file = Join-Path `$instance `$name
            if (Test-Path -LiteralPath `$file) {
                Copy-Item -LiteralPath `$file -Destination (Join-Path `$evidence ("`$loader-" + (Split-Path -Leaf `$file)))
            }
        }
        foreach (`$folder in @('crash-reports','screenshots')) {
            `$directory = Join-Path `$instance `$folder
            if (Test-Path -LiteralPath `$directory) {
                `$destination = Join-Path `$evidence "`$loader-`$folder"
                New-Item -ItemType Directory -Path `$destination -Force | Out-Null
                Get-ChildItem -LiteralPath `$directory -File | Where-Object { `$_.Extension -in @('.txt','.png') } |
                    ForEach-Object { Copy-Item -LiteralPath `$_.FullName -Destination `$destination }
            }
        }
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory('$report', '$remoteArchive')
}
(Get-FileHash -LiteralPath '$remoteArchive' -Algorithm SHA256).Hash.ToLowerInvariant()
"@
$local = Join-Path $repo "build\foxy-tests\$RunId"
New-Item -ItemType Directory -Path $local -Force | Out-Null
$helper = Join-Path $local 'collect-client-node.ps1'
[IO.File]::WriteAllText($helper, $workerText, [Text.UTF8Encoding]::new($false))
$identity = Join-Path $env:USERPROFILE '.ssh\desktop-ms-xamanfjjoqzl_ed25519\codex_desktop_ed25519'
$known = Join-Path $ControllerWorkspace 'scripts\desktop_known_hosts'
$scp = "$env:WINDIR\System32\OpenSSH\scp.exe"
$options = @('-q', '-i', $identity, '-o', 'IdentitiesOnly=yes', '-o', 'BatchMode=yes',
    '-o', 'PasswordAuthentication=no', '-o', 'StrictHostKeyChecking=yes', '-o', 'HostKeyAlgorithms=ssh-ed25519',
    '-o', "UserKnownHostsFile=$known", '-o', 'ConnectTimeout=8')
$remoteHelper = "$report\collect-client-node.ps1"
& $scp @options $helper ("foxy@100.121.97.8:" + $remoteHelper.Replace('\','/'))
if ($LASTEXITCODE -ne 0) { throw 'Client collector transfer failed' }
$helperHash = (Get-FileHash -LiteralPath $helper -Algorithm SHA256).Hash
$result = & $connect -PowerShellCommand "if((Get-FileHash -LiteralPath '$remoteHelper' -Algorithm SHA256).Hash -ne '$helperHash'){throw 'Client collector changed'}; & 'C:\Program Files\PowerShell\7\pwsh.exe' -NoProfile -File '$remoteHelper'; if(`$LASTEXITCODE -ne 0){throw 'Client collector failed'}"
$expected = ($result -join '').Trim()
if ($expected -notmatch '^[a-f0-9]{64}$') { throw 'Invalid node evidence hash' }
$archive = Join-Path $local 'client-evidence.zip'
& $scp @options ("foxy@100.121.97.8:" + $remoteArchive.Replace('\','/')) $archive
if ($LASTEXITCODE -ne 0 -or (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne $expected) {
    throw 'Client evidence transfer/checksum failed'
}
$destination = Join-Path $local 'evidence'
if (-not (Test-Path -LiteralPath $destination)) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory($archive, $destination)
}
Write-Output "Verified client evidence: $destination"
