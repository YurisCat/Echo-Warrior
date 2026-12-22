[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^pet-acceptance-[A-Za-z0-9-]+$')][string]$RunId,
    [string[]]$Loaders,
    [ValidateSet('26.1.2','26.3')][string]$LegacyMinecraft='26.1.2',
    [ValidateSet('1.20.1','1.21.1','26.1.2','26.3')][string]$TargetMinecraft='26.3',
    [ValidateSet('0.3.0','0.3.1')][string]$LegacyVersion='0.3.0',
    [ValidatePattern('^pet-main-[0-9]{8}T[0-9]{6}Z-[0-9]+$')][string]$LegacyRuntimeId='pet-main-20261113T013950Z-68344',
    [ValidatePattern('^(?:pet-main-)?[0-9]{8}T[0-9]{6}Z-[0-9]+$')][string]$TargetRuntimeId='pet-main-20261113T062938Z-20980',
    [ValidatePattern('^pet-acceptance-[A-Za-z0-9-]+$')][string]$LegacyFixtureRunId,
    [switch]$TunerOnly,
    [switch]$VerifyGear,
    [ValidateSet('reach','xp')][string]$TunerRegression
)
$ErrorActionPreference='Stop'
if($env:COMPUTERNAME -ne 'FOXY-NODE'){throw 'Real multiplayer acceptance belongs on FOXY-NODE'}
if($TunerRegression -and !$TunerOnly){throw 'TunerRegression requires TunerOnly'}
$compatibility=$TargetMinecraft -in @('1.20.1','1.21.1')
if($compatibility -and (!$TunerOnly -or $TunerRegression)){throw '1.x supports only the basic tuner case'}
if($VerifyGear -and (!$compatibility -or !$TunerOnly)){throw 'VerifyGear requires an isolated 1.x tuner pair'}
if($VerifyGear){$env:ECHO_WARRIOR_VERIFY_GEAR='1'}
if($compatibility -ne ($TargetRuntimeId -notlike 'pet-main-*')){throw 'Selected server runtime ID does not match the target version'}
$supportedLoaders=if($TargetMinecraft -eq '1.20.1'){@('fabric','forge')}else{@('fabric','neoforge')}
if(-not $PSBoundParameters.ContainsKey('Loaders')){$Loaders=$supportedLoaders}
$Loaders=@($Loaders|ForEach-Object{$_ -split ','})
if(-not $Loaders.Count -or @($Loaders|Where-Object{$_ -notin $supportedLoaders}).Count){throw 'Invalid loader'}
$source=Split-Path -Parent $PSScriptRoot
$games="D:\Games-Terminal\EchoWarrior\$RunId"
$reports="D:\Artifacts-Terminal\Reports\EchoWarrior\$RunId"
$python='C:\Program Files\Python314\python.exe'
$pwsh='C:\Program Files\PowerShell\7\pwsh.exe'
$oldRuntime="D:\Games-Terminal\EchoWarrior\$LegacyRuntimeId"
$newRuntime="D:\Games-Terminal\EchoWarrior\$TargetRuntimeId"
if ($LegacyMinecraft -eq '26.3' -and $TargetMinecraft -eq '26.1.2') {throw 'A newer world cannot be downgraded'}
$targetProject=if($TargetMinecraft -eq '26.1.2'){$source}else{"$source\versions\$TargetMinecraft"}
$versionLine=Select-String -LiteralPath "$targetProject\gradle.properties" -Pattern '^mod_version=([0-9A-Za-z.-]+)$'
if (-not $versionLine) {throw 'Missing target candidate version'}
$targetVersion=$versionLine.Matches[0].Groups[1].Value
$script:clients=@{}
$script:serverProcess=$null
$script:serverRoot=''
$status=@{run=$RunId;state='running';started_utc=[DateTime]::UtcNow.ToString('o');cases=@();legacy_fixture_run=$LegacyFixtureRunId
    minecraft=$TargetMinecraft;runtime=$TargetRuntimeId;loaders=$Loaders;version=$targetVersion}
if(Test-Path -LiteralPath $games){throw 'Fresh acceptance run required'}
if(Test-Path -LiteralPath 'D:\Workspace-Terminal\EchoWarrior\active-test.lock'){throw 'Node is busy'}
New-Item -ItemType Directory -Path $games,$reports|Out-Null
function Save-Status {$status|ConvertTo-Json -Depth 12|Set-Content -LiteralPath "$reports\status.json" -Encoding UTF8}
function Start-Logged([string]$Executable,[string[]]$Arguments,[string]$Name) {
    $quoted=@($Arguments|ForEach-Object{'"'+$_.Replace('"','\"')+'"'})
    $p=Start-Process -FilePath $Executable -ArgumentList $quoted -WorkingDirectory $source -WindowStyle Hidden `
        -RedirectStandardOutput "$reports\$Name.out.log" -RedirectStandardError "$reports\$Name.err.log" -PassThru
    $null=$p.Handle
    return $p
}
function Wait-Logged($Process,[string]$Name,[int]$Seconds=900){
    if(-not $Process.WaitForExit($Seconds*1000)){throw "$Name timed out; PID $($Process.Id)"}
    if($Process.ExitCode -ne 0){throw "$Name exited $($Process.ExitCode); preserved logs in $reports"}
}
function Run-Logged([string]$Executable,[string[]]$Arguments,[string]$Name){
    $p=Start-Logged $Executable $Arguments $Name
    Wait-Logged $p $Name
}
function Get-CompatibilityRuntime([string]$Mc,[string]$Loader){
    # A compatibility suite can contain extra joint-mod boots. Only reuse a passed baseline.
    $suite=if($Mc -eq '1.20.1'){'compatibility-1.20.1-smoke'}else{'compatibility-1.21.1-production-smoke'}
    $world=if($Mc -eq '1.20.1'){'bootstrap-test-world'}else{'performance-test-world'}
    $found=@(foreach($entry in Get-ChildItem -LiteralPath "$newRuntime\$suite" -Directory){
        $candidate=Join-Path $entry.FullName $Loader
        if(-not (Test-Path -LiteralPath "$candidate\$world\level.dat")){continue}
        $report=Get-Content -LiteralPath (Join-Path $entry.FullName 'report.json') -Raw|ConvertFrom-Json
        $result=$report.results.$Loader
        if(-not $result.passed){continue}
        $mods=@(Get-ChildItem -LiteralPath "$candidate\mods" -Filter '*.jar' -File)
        if(@($mods|Where-Object{$_.Name -notmatch '^(echo-warrior-|geckolib-|fabric-api-)'}).Count){continue}
        if($mods.Count -ne @($result.artifacts.PSObject.Properties).Count -or
            @($mods|Where-Object{$_.Name -like "echo-warrior-$Loader-$Mc-*.jar"}).Count -ne 1 -or
            @($mods|Where-Object{$_.Name -like "geckolib-$Loader-$Mc-*.jar"}).Count -ne 1 -or
            ($Loader -eq 'fabric' -and @($mods|Where-Object{$_.Name -like "fabric-api-*+$Mc.jar"}).Count -ne 1)){
            throw "Incomplete or mismatched $Mc $Loader baseline"
        }
        foreach($mod in $mods){
            if((Get-FileHash -LiteralPath $mod.FullName -Algorithm SHA256).Hash -ne $result.artifacts.($mod.Name)){
                throw "Base server mod no longer matches its acceptance report: $($mod.Name)"
            }
        }
        $candidate
    })
    if($found.Count -ne 1){throw "Expected one passed baseline for $Mc $Loader, found $($found.Count)"}
    return $found[0]
}
function Start-Server([string]$Prefix,[string]$Mc,[string]$Loader,[string]$Jar,[string]$World=''){
    $status.current=$Prefix;$status.phase='server';Save-Status
    $script:serverRoot="$games\$Prefix-server"
    $runtime=if($compatibility){
        Get-CompatibilityRuntime $Mc $Loader
    }elseif($Prefix -like 'legacy-*'){"$oldRuntime\$Loader"}else{"$newRuntime\$Loader"}
    $jdk=switch($Mc){'1.20.1'{17} '1.21.1'{21} default{25}}
    $args=@('-u',"$source\scripts\pet-acceptance-server.py",'--source-runtime',$runtime,
        '--root',$script:serverRoot,'--echo-jar',$Jar,'--java',"$source\.toolchains\jdk-$jdk\bin\java.exe",
        '--minecraft',$Mc,'--loader',$Loader)
    if($World){$args+=@('--world',$World)}
    $script:serverProcess=Start-Logged $python $args "$Prefix-server"
    $until=[DateTime]::UtcNow.AddSeconds(180)
    do {
        if(Test-Path -LiteralPath "$script:serverRoot\acceptance-server-state.json"){
            $s=Get-Content -LiteralPath "$script:serverRoot\acceptance-server-state.json" -Raw|ConvertFrom-Json
            if($s.state -eq 'ready'){return}
            if($s.state -eq 'failed'){throw $s.worker_error}
        }
        if($script:serverProcess.HasExited){throw "Server worker exited before ready: $Prefix"}
        Start-Sleep -Milliseconds 250
    }while([DateTime]::UtcNow -lt $until)
    throw "Server not ready: $Prefix"
}
function Prepare-Client([string]$Prefix,[string]$Mc,[string]$Loader,[string]$Jar,[string]$Role,[string]$Suffix=''){
    $label="$Prefix-$Role$Suffix"
    Run-Logged $python @('-u',"$source\scripts\prepare-pet-acceptance-client.py",
        '--baseline','--minecraft',$Mc,'--loader',$Loader,'--mode','multiplayer',
        '--root',$games,'--mods',"$script:serverRoot\mods",'--echo-jar',$Jar,
        '--username',$(if($Role -eq 'owner'){'EchoPetOwner'}else{'EchoPetGuest'}),'--label',$label) "$label-prepare"
    return $label
}
function Write-Pair([string]$Prefix,[string]$Mc,[string]$OwnerLabel,[string]$GuestLabel,[string]$Suffix=''){
    $entries=@($OwnerLabel,$GuestLabel)|ForEach-Object{
        $p="$games\$_\launch.json";@{path=$p;sha256=(Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash}
    }
    $path="$games\$Prefix$Suffix-pair.json"
    @{run_root=$games;minecraft=$Mc;server='127.0.0.1:25671';max_clients=2;launches=@($entries)}|
        ConvertTo-Json -Depth 8|Set-Content -LiteralPath $path -Encoding UTF8
    @{owner=$OwnerLabel;guest=$GuestLabel}|ConvertTo-Json|Set-Content -LiteralPath "$games\$Prefix-clients.json" -Encoding UTF8
    return $path
}
function Start-Client([string]$Label,[string]$Mc,[string]$Loader,[string]$Role,[string]$Pair){
    $target=if($Mc -eq '26.1.2'){'Current'}else{$Mc}
    $loaderName=switch($Loader){'fabric'{'Fabric'} 'forge'{'Forge'} 'neoforge'{'NeoForge'}}
    $args=@('-NoProfile','-WindowStyle','Hidden','-File',"$source\scripts\run-test-client.ps1",
        '-TargetVersion',$target,'-Loader',$loaderName,'-Production','-PreparedProductionLaunch',"$games\$Label\launch.json",
        '-MultiplayerTestManifest',$Pair,'-AcceptancePlayer',$(if($Role -eq 'owner'){'EchoPetOwner'}else{'EchoPetGuest'}))
    $script:clients[$Role]=Start-Logged $pwsh $args "$Label-client"
    Start-Sleep -Seconds 2
}
function Start-Pair([string]$Prefix,[string]$Mc,[string]$Loader,[string]$Jar){
    $status.phase='prepare-clients';Save-Status
    $owner=Prepare-Client $Prefix $Mc $Loader $Jar 'owner'
    $guest=Prepare-Client $Prefix $Mc $Loader $Jar 'guest'
    $pair=Write-Pair $Prefix $Mc $owner $guest
    $status.phase='clients';Save-Status
    Start-Client $owner $Mc $Loader 'owner' $pair
    Start-Client $guest $Mc $Loader 'guest' $pair
}
function Run-Case([string]$Prefix,[string]$Loader,[string]$Phase){
    $status.phase=$Phase;Save-Status
    Run-Logged $python @('-u',"$source\scripts\acceptance_263.py",'--root',$games,'--prefix',$Prefix,
        '--loader',$Loader,'--phase',$Phase,'--legacy-minecraft',$LegacyMinecraft,'--legacy-version',$LegacyVersion,
        '--target-minecraft',$TargetMinecraft) "$Prefix-$Phase"
    $result=Get-Content -LiteralPath "$games\$Prefix-$Phase-evidence-1\result.json" -Raw|ConvertFrom-Json
    if($result.state -ne 'passed'){throw "Case result failed: $Prefix-$Phase"}
    $status.cases+=@{prefix=$Prefix;phase=$Phase;passed=$true;steps=$result.steps.Count}
    Save-Status
}
function Wait-Closed {
    foreach($role in @($script:clients.Keys)){Wait-Logged $script:clients[$role] "$role-client" 30}
    Wait-Logged $script:serverProcess 'server' 45
    $script:clients=@{};$script:serverProcess=$null
    if(Test-Path -LiteralPath 'D:\Workspace-Terminal\EchoWarrior\active-test.lock'){throw 'Previous server lock remains'}
}
try {
    Save-Status
    $manifest=Get-Content -LiteralPath "$source\foxy-source-manifest.json" -Raw|ConvertFrom-Json
    foreach($file in $manifest.files.PSObject.Properties){
        if((Get-FileHash -LiteralPath (Join-Path $source $file.Name) -Algorithm SHA256).Hash.ToLowerInvariant() -ne $file.Value){
            throw "Staged source changed: $($file.Name)"
        }
    }
    foreach($loader in $Loaders){
        $legacyName="echo-warrior-$loader-$LegacyMinecraft-$LegacyVersion.jar"
        $legacyJar="$source\acceptance-legacy\$legacyName"
        if (-not (Test-Path -LiteralPath $legacyJar)) {$legacyJar="$oldRuntime\$loader\mods\$legacyName"}
        $newJar="$targetProject\$loader\build\libs\echo-warrior-$loader-$TargetMinecraft-$targetVersion.jar"
        if ($TunerOnly) {
            Start-Server "upgrade-$loader" $TargetMinecraft $loader $newJar
            Start-Pair "upgrade-$loader" $TargetMinecraft $loader $newJar
            Run-Case "upgrade-$loader" $loader "tuner$TunerRegression"
            Wait-Closed
            continue
        }
        $prior=if($LegacyFixtureRunId){"D:\Games-Terminal\EchoWarrior\$LegacyFixtureRunId"}else{''}
        $priorEvidence="$prior\legacy-$loader-legacy-evidence-1"
        if($prior -and (Test-Path -LiteralPath "$priorEvidence\result.json")){
            $r=Get-Content -LiteralPath "$priorEvidence\result.json" -Raw|ConvertFrom-Json
            $s=Get-Content -LiteralPath "$prior\legacy-$loader-server\acceptance-server-state.json" -Raw|ConvertFrom-Json
            if($r.state -ne 'passed' -or $s.state -ne 'stopped' -or -not $s.normal_save -or $s.exit_code -ne 0 -or
                $s.artifacts.$legacyName -ne (Get-FileHash -LiteralPath $legacyJar -Algorithm SHA256).Hash.ToLowerInvariant()){
                throw 'Only a passed normally saved legacy fixture may be reused'
            }
            $hashes=Get-Content -LiteralPath "$priorEvidence\world-sha256.json" -Raw|ConvertFrom-Json
            foreach($file in $hashes.PSObject.Properties){
                if((Get-FileHash -LiteralPath (Join-Path "$prior\legacy-$loader-server\acceptance-world" $file.Name) -Algorithm SHA256).Hash.ToLowerInvariant() -ne $file.Value){
                    throw 'Legacy fixture source changed'
                }
            }
            New-Item -ItemType Directory -Path "$games\legacy-$loader-server"|Out-Null
            Copy-Item -LiteralPath "$prior\legacy-$loader-server\acceptance-world" -Destination "$games\legacy-$loader-server\acceptance-world" -Recurse
            Copy-Item -LiteralPath "$prior\legacy-$loader-server\acceptance-server-state.json" -Destination "$games\legacy-$loader-server"
            Copy-Item -LiteralPath $priorEvidence -Destination "$games\legacy-$loader-legacy-evidence-1" -Recurse
            $status.cases+=@{prefix="legacy-$loader";phase='legacy';passed=$true;reused_from=$LegacyFixtureRunId;steps=$r.steps.Count}
            Save-Status
        }else{
            Start-Server "legacy-$loader" $LegacyMinecraft $loader $legacyJar
            Start-Pair "legacy-$loader" $LegacyMinecraft $loader $legacyJar
            Run-Case "legacy-$loader" $loader 'legacy'
            Wait-Closed
        }
        $legacyWorld="$games\legacy-$loader-server\acceptance-world"
        Start-Server "upgrade-$loader" $TargetMinecraft $loader $newJar $legacyWorld
        Start-Pair "upgrade-$loader" $TargetMinecraft $loader $newJar
        Run-Case "upgrade-$loader" $loader 'upgrade'
        Wait-Logged $script:clients['guest'] 'disconnected-guest' 30
        $guest=Prepare-Client "upgrade-$loader" $TargetMinecraft $loader $newJar 'guest' '-reconnect'
        $pair=Write-Pair "upgrade-$loader" $TargetMinecraft "upgrade-$loader-owner" $guest '-reconnect'
        Start-Client $guest $TargetMinecraft $loader 'guest' $pair
        Run-Case "upgrade-$loader" $loader 'reconnected'
        Wait-Closed
        Start-Server "restart-$loader" $TargetMinecraft $loader $newJar "$games\upgrade-$loader-server\acceptance-world"
        Start-Pair "restart-$loader" $TargetMinecraft $loader $newJar
        Run-Case "restart-$loader" $loader 'restart'
        Wait-Closed
        $oldHashes=Get-Content -LiteralPath "$games\legacy-$loader-legacy-evidence-1\world-sha256.json" -Raw|ConvertFrom-Json
        foreach($file in $oldHashes.PSObject.Properties){
            if((Get-FileHash -LiteralPath (Join-Path $legacyWorld $file.Name) -Algorithm SHA256).Hash.ToLowerInvariant() -ne $file.Value){
                throw 'Legacy source world was modified during upgrade'
            }
        }
    }
    $status.state='passed'
} catch {
    $status.state='failed';$status.error=$_.Exception.ToString()
} finally {
    # On failure, request graceful termination only of this run's registered clients/server.
    if($status.state -eq 'failed'){
        foreach($label in @(Get-ChildItem -LiteralPath $games -Directory|Where-Object{$_.Name -match '-(owner|guest)(-reconnect)?$'})){
            $q=Join-Path $label.FullName 'acceptance-queue'
            if(Test-Path -LiteralPath $q){
                $numbers=@(Get-ChildItem -LiteralPath $q -Filter '*.json'|Where-Object{$_.BaseName -match '^\d+$'}|ForEach-Object{[int]$_.BaseName})
                $next=if($numbers.Count){($numbers|Measure-Object -Maximum).Maximum+1}else{1}
                [IO.File]::WriteAllText((Join-Path $q ('{0:d5}.json' -f [int]$next)),'{"action":"stop"}',[Text.UTF8Encoding]::new($false))
            }
        }
        if($script:serverProcess -and -not $script:serverProcess.HasExited){
            $q=Join-Path $script:serverRoot 'acceptance-control'
            $numbers=@(Get-ChildItem -LiteralPath $q -Filter '*.json'|Where-Object{$_.BaseName -match '^\d+$'}|ForEach-Object{[int]$_.BaseName})
            $next=if($numbers.Count){($numbers|Measure-Object -Maximum).Maximum+1}else{1}
            [IO.File]::WriteAllText((Join-Path $q ('{0:d5}.json' -f [int]$next)),'{"commands":["stop"]}',[Text.UTF8Encoding]::new($false))
            $null=$script:serverProcess.WaitForExit(45000)
        }
    }
    $status.finished_utc=[DateTime]::UtcNow.ToString('o');Save-Status
}
