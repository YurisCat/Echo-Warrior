[CmdletBinding()]
param(
    [string]$TestWorldName = 'CATTEST',
    [ValidateSet('Current', '26.3', '1.21.1', '1.20.1')]
    [string]$TargetVersion = 'Current',
    [ValidateSet('Fabric', 'NeoForge', 'Forge')]
    [string]$Loader = 'Fabric',
    [switch]$RequireExistingWorld,
    [switch]$StartupOnly,
    [switch]$PauseOnJoin,
    [switch]$Production,
    [string]$PreparedProductionLaunch,
    [string]$MultiplayerTestManifest,
    [ValidateSet('EchoPetOwner','EchoPetGuest')]
    [string]$AcceptancePlayer,
    [ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')]
    [string]$ProductionForgeVersion,
    [ValidateRange(30, 300)]
    [int]$TimeoutSeconds = 120
)

$ErrorActionPreference = 'Stop'
if ($PreparedProductionLaunch -and (-not $Production -or $PauseOnJoin)) {
    throw 'PreparedProductionLaunch requires Production; its descriptor selects interactive or automated acceptance.'
}
if ($MultiplayerTestManifest -and (-not $PreparedProductionLaunch -or $StartupOnly)) {
    throw 'MultiplayerTestManifest requires a prepared interactive production launch.'
}
if ($AcceptancePlayer -and -not $MultiplayerTestManifest) {
    throw 'AcceptancePlayer is limited to a registered two-client test.'
}
if ($Production -and -not $PreparedProductionLaunch -and
        ($TargetVersion -ne '1.20.1' -or ($StartupOnly -eq $PauseOnJoin))) {
    throw 'Production requires 1.20.1 and exactly one of StartupOnly or PauseOnJoin.'
}
if ($ProductionForgeVersion -and (-not $Production -or $Loader -ne 'Forge')) {
    throw 'ProductionForgeVersion requires an isolated Forge production-client run.'
}
if ($PauseOnJoin -and $TargetVersion -ne '1.20.1') {
    throw 'PauseOnJoin currently supports the isolated 1.20.1 client only.'
}
$projectRoot = Split-Path -Parent $PSScriptRoot
$focusScript = Join-Path $PSScriptRoot 'focus-test-client-window.ps1'
. (Join-Path $PSScriptRoot 'client-smoke-log.ps1')
. (Join-Path $PSScriptRoot 'prepared-client-pair.ps1')

function Get-DescendantProcessIds {
    param([int]$RootProcessId)

    $all = @(Get-CimInstance Win32_Process -ErrorAction SilentlyContinue)
    $known = [System.Collections.Generic.HashSet[int]]::new()
    [void]$known.Add($RootProcessId)
    $changed = $true
    while ($changed) {
        $changed = $false
        foreach ($process in $all) {
            $processId = [int]$process.ProcessId
            if ($known.Contains($processId)) { continue }
            if ($known.Contains([int]$process.ParentProcessId)) {
                [void]$known.Add($processId)
                $changed = $true
            }
        }
    }
    # Console hosts manage their own lifetime. Killing one while a cmd/Java child
    # is attaching can cause STATUS_DLL_INIT_FAILED and leave a system error dialog.
    # They remain in the traversal so their descendants can still be discovered.
    $consoleIds = @($all | Where-Object { $_.Name -in @('conhost.exe', 'OpenConsole.exe') } |
        ForEach-Object { [int]$_.ProcessId })
    return @($known | Where-Object { $_ -ne $RootProcessId -and $_ -notin $consoleIds })
}

if (($TargetVersion -eq '1.20.1' -and $Loader -eq 'NeoForge') -or
    ($TargetVersion -ne '1.20.1' -and $Loader -eq 'Forge')) {
    throw "Unsupported loader/version pair: $TargetVersion $Loader. 1.20.1 uses Fabric or Forge."
}

if ($TargetVersion -in @('1.21.1', '1.20.1')) {
    $buildRoot = Join-Path $projectRoot "versions\$TargetVersion"
    $javaCandidates = @(
        @(
            $env:ECHO_WARRIOR_JAVA21_HOME,
            (Join-Path $projectRoot '.toolchains\jdk-21'),
            'C:\Program Files\Java\jdk-21',
            'C:\Program Files\Java\jdk-21.0.10',
            'C:\Program Files\Eclipse Adoptium\jdk-21'
        ) | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\java.exe')) }
    )
    if ($javaCandidates.Count -eq 0) {
        throw 'Java 21 was not found. Set ECHO_WARRIOR_JAVA21_HOME to a JDK 21 directory.'
    }
    $jdkRoot = (Resolve-Path -LiteralPath $javaCandidates[0]).Path
    if ($TargetVersion -eq '1.20.1') {
        # Gradle runs on 21; the isolated build selects a Java 17 client toolchain.
        $loaderId = $Loader.ToLowerInvariant()
        $runDirectory = Join-Path $buildRoot "run-$loaderId"
        $clientProjectDirectory = Join-Path $buildRoot $loaderId
        $task = ":${loaderId}:runClient"
        $quickPlayProperty = if ($Loader -eq 'Fabric') { 'quickPlayWorld' } else { 'quickPlayWorldForge' }
        $clientUsername = "Echo1201$Loader"
    } elseif ($Loader -eq 'Fabric') {
        $runDirectory = Join-Path $buildRoot 'run-fabric'
        $clientProjectDirectory = Join-Path $buildRoot 'fabric'
        $task = ':fabric:runClient'
        $quickPlayProperty = 'quickPlayWorld'
        $clientUsername = 'Echo1211Fabric'
    } else {
        $runDirectory = Join-Path $buildRoot 'run-neoforge'
        $clientProjectDirectory = Join-Path $buildRoot 'neoforge'
        $task = ':neoforge:runClient'
        $quickPlayProperty = 'quickPlayWorldNeoForge'
        $clientUsername = 'Echo1211Neo'
    }
}
else {
    $buildRoot = if ($TargetVersion -eq '26.3') { Join-Path $projectRoot 'versions\26.3' } else { $projectRoot }
    $jdkRoot = Join-Path $projectRoot '.toolchains\jdk-25'
    if ($Loader -eq 'Fabric') {
        $runDirectory = Join-Path $buildRoot 'run'
        $clientProjectDirectory = Join-Path $buildRoot 'fabric'
        $task = ':fabric:runClient'
        $quickPlayProperty = 'quickPlayWorld'
        $clientUsername = 'EchoWarriorDev'
    } else {
        $runDirectory = Join-Path $buildRoot 'run-neoforge'
        $clientProjectDirectory = Join-Path $buildRoot 'neoforge'
        $task = ':neoforge:runClient'
        $quickPlayProperty = 'quickPlayWorldNeoForge'
        $clientUsername = 'EchoNeoForge'
    }
}

$wrapperRoot = if ($TargetVersion -eq '26.3') { $buildRoot } else { $projectRoot }
$clientBuildPath = Join-Path $clientProjectDirectory 'build.gradle'
$clientBuild = Get-Content -LiteralPath $clientBuildPath -Raw
$configuredUsername = [regex]::Match($clientBuild, "--username=([^']+)'")
if (-not $configuredUsername.Success -or $configuredUsername.Groups[1].Value -cne $clientUsername) {
    throw "Client username differs between the launcher and $clientBuildPath."
}
if ($clientUsername -notmatch '^[A-Za-z0-9_]{1,16}$') {
    throw "Client username '$clientUsername' violates the Minecraft login protocol limit."
}
if ($AcceptancePlayer) { $clientUsername = $AcceptancePlayer }

$javaExecutable = Join-Path $jdkRoot 'bin\java.exe'
if (-not (Test-Path -LiteralPath $javaExecutable)) {
    throw "Project Java runtime is missing: $javaExecutable"
}

$escapedRunDirectory = [regex]::Escape($runDirectory)
$escapedClientProjectDirectory = [regex]::Escape($clientProjectDirectory)
$escapedClientUsername = [regex]::Escape($clientUsername)
$expectedMinecraft = if ($TargetVersion -eq 'Current') { '26.1.2' } else { $TargetVersion }
$peerArguments = @()
if ($MultiplayerTestManifest) {
    $peerArguments = @(Get-PreparedClientPair -ManifestPath $MultiplayerTestManifest `
        -DescriptorPath $PreparedProductionLaunch -MinecraftVersion $expectedMinecraft)
}
$clientMainPattern = 'net\.minecraft\.client\.main\.Main|net\.fabricmc\.devlaunchinjector\.Main|net\.fabricmc\.loader\.impl\.launch\.knot\.KnotClient|net\.neoforged\.devlaunch\.Main|cpw\.mods\.bootstraplauncher\.BootstrapLauncher.*(?:forgeclient|client)|gradle-wrapper\.jar.*runClient\b|client-arguments\.txt'
$allRunningClients = @(Get-CimInstance Win32_Process -ErrorAction Stop |
    Where-Object { $_.Name -match '^javaw?\.exe$' -and $_.CommandLine -match $clientMainPattern })
$runningClient = $allRunningClients |
    Where-Object {
        $_.Name -match '^javaw?\.exe$' -and
        $_.CommandLine -match $clientMainPattern -and
        ($_.CommandLine -match $escapedRunDirectory -or
            $_.CommandLine -match $escapedClientProjectDirectory -or
            $_.CommandLine -match "--username(?:=|\s)$escapedClientUsername(?:\s|$)")
    } |
    Select-Object -First 1

if ($runningClient) {
    Write-Host "Echo Warrior $TargetVersion $Loader development client is already running (PID $($runningClient.ProcessId))."
    if ($StartupOnly) { throw 'Existing client is not evidence of a new automated test; close it before running StartupOnly.' }
    if (-not $StartupOnly -and -not $PauseOnJoin) {
        & $focusScript -ProjectRoot $buildRoot -ProcessId $runningClient.ProcessId -TimeoutSeconds 10
    }
    exit 0
}
if ($allRunningClients.Count -gt 1 -or @($allRunningClients |
        Where-Object { -not (Test-PreparedPeerProcess $_.CommandLine $peerArguments) }).Count -gt 0) {
    $otherClient = $allRunningClients | Select-Object -First 1
    throw "Another Minecraft development client is already running (PID $($otherClient.ProcessId)); refusing to launch a concurrent client."
}

$productionLaunch = $null
if ($Production) {
    if ($PreparedProductionLaunch) {
        $descriptorPath = (Resolve-Path -LiteralPath $PreparedProductionLaunch).Path
    } else {
        $prepareArguments = @('--loader', $Loader.ToLowerInvariant())
        if ($ProductionForgeVersion) { $prepareArguments += @('--forge-version', $ProductionForgeVersion) }
        if ($PauseOnJoin) { $prepareArguments += '--pause-on-join' }
        & python (Join-Path $PSScriptRoot 'prepare-1.20.1-production-client.py') @prepareArguments
        if ($LASTEXITCODE -ne 0) { throw 'Production client preparation failed.' }
        $descriptorPath = Join-Path $projectRoot "build\compatibility-1.20.1-production-client\latest-$($Loader.ToLowerInvariant())-launch.json"
    }
    $productionLaunch = Get-Content -LiteralPath $descriptorPath -Raw | ConvertFrom-Json
    if ($PreparedProductionLaunch) {
        if ($productionLaunch.production -ne $true -or $productionLaunch.loader -ne $Loader.ToLowerInvariant() -or
                $productionLaunch.minecraft -ne $expectedMinecraft -or $productionLaunch.username -cne $clientUsername) {
            throw 'Prepared descriptor must match the selected production version, loader and test identity.'
        }
        $expectedPreparedJava = if ($TargetVersion -eq '1.20.1') {
            Join-Path $projectRoot '.toolchains\jdk-17\bin\java.exe'
        } else { $javaExecutable }
        if ((Resolve-Path -LiteralPath $productionLaunch.java).Path -ne
                (Resolve-Path -LiteralPath $expectedPreparedJava).Path) {
            throw 'Prepared production client must use the selected version-specific Java runtime.'
        }
        $preparedRoot = (Resolve-Path -LiteralPath $productionLaunch.run_directory).Path
        $preparedArguments = (Resolve-Path -LiteralPath $productionLaunch.argument_file).Path
        if ((Split-Path -Parent $preparedArguments) -ne $preparedRoot -or
                (Split-Path -Parent $descriptorPath) -ne $preparedRoot) {
            throw 'Prepared argument file and descriptor must be inside the isolated instance.'
        }
        if ((Get-FileHash -LiteralPath $preparedArguments -Algorithm SHA256).Hash -ne
                $productionLaunch.argument_sha256) {
            throw 'Prepared production arguments changed after staging.'
        }
        if (@($productionLaunch.artifacts.PSObject.Properties).Count -eq 0) {
            throw 'Prepared production launch must record its mod hashes.'
        }
        foreach ($artifactName in $productionLaunch.artifacts.PSObject.Properties.Name) {
            if ([IO.Path]::GetFileName($artifactName) -cne $artifactName -or
                    $artifactName -notlike '*.jar') { throw 'Unsafe production artifact name.' }
        }
        $preparedModNames = @($productionLaunch.artifacts.PSObject.Properties.Name | Sort-Object)
        $actualModNames = @(Get-ChildItem -LiteralPath (Join-Path $preparedRoot 'mods') -File -Filter '*.jar' |
            Select-Object -ExpandProperty Name | Sort-Object)
        if (@(Compare-Object $preparedModNames $actualModNames).Count -ne 0) {
            throw 'Prepared production mod list changed after staging.'
        }
    }
    $runDirectory = $productionLaunch.run_directory
    $escapedRunDirectory = [regex]::Escape($runDirectory)
    $escapedClientProjectDirectory = $escapedRunDirectory
    foreach ($artifact in $productionLaunch.artifacts.PSObject.Properties) {
        $actualHash = (Get-FileHash -LiteralPath (Join-Path $runDirectory "mods\$($artifact.Name)") -Algorithm SHA256).Hash
        if ($actualHash -ne $artifact.Value) { throw "Production artifact changed after staging: $($artifact.Name)" }
    }
    $preparationClients = @(Get-CimInstance Win32_Process -ErrorAction Stop |
        Where-Object { $_.Name -match '^javaw?\.exe$' -and $_.CommandLine -match $clientMainPattern } |
        Select-Object ProcessId,CommandLine)
    if ($preparationClients.Count -gt 1 -or @($preparationClients |
            Where-Object { -not (Test-PreparedPeerProcess $_.CommandLine $peerArguments) }).Count -gt 0) {
        throw 'An unregistered client started during preparation; refusing concurrent launch.'
    }
}

$env:JAVA_HOME = $jdkRoot
$env:Path = "$(Join-Path $jdkRoot 'bin');$env:Path"
$worldPath = Join-Path $runDirectory "saves\$TestWorldName"
$expectsQuickPlayWorld = Test-Path -LiteralPath $worldPath
if (($StartupOnly -or $PauseOnJoin) -and $TargetVersion -in @('1.21.1', '1.20.1')) {
    New-Item -ItemType Directory -Path $runDirectory -Force | Out-Null
    $optionsPath = Join-Path $runDirectory 'options.txt'
    $optionLines = @(if (Test-Path -LiteralPath $optionsPath) {
        @(Get-Content -LiteralPath $optionsPath)
    } else {
        if ($TargetVersion -eq '1.20.1') { @('version:3465') } else { @('version:3955') }
    })
    # WinPS unwraps one output line to a string; without the outer @(), += concatenates keys.
    # Repair only the exact malformed line produced by the older internal launcher.
    if ($optionLines.Count -eq 1 -and $optionLines[0] -match '^version:(\d+)(onboardAccessibility:false)+$') {
        $optionLines = @("version:$($Matches[1])", 'onboardAccessibility:false')
    }
    $onboardingIndex = -1
    for ($index = 0; $index -lt $optionLines.Count; $index++) {
        if ($optionLines[$index] -match '^onboardAccessibility:') {
            $onboardingIndex = $index
            break
        }
    }
    if ($onboardingIndex -ge 0) {
        $optionLines[$onboardingIndex] = 'onboardAccessibility:false'
    } else {
        $optionLines += 'onboardAccessibility:false'
    }
    [System.IO.File]::WriteAllLines(
        $optionsPath,
        $optionLines,
        [System.Text.UTF8Encoding]::new($false)
    )
}
$gradleArguments = @('-p', $buildRoot, $task, '--console=plain', '--no-daemon')
if ($expectsQuickPlayWorld) {
    $gradleArguments += "-P$quickPlayProperty=$TestWorldName"
    if ($StartupOnly) {
        $gradleArguments += '-PautoPauseAfterQuickPlay=true'
    }
    if ($PauseOnJoin) {
        $gradleArguments += '-PpauseOnJoin=true'
    }
    Write-Host "Launching Echo Warrior $TargetVersion $Loader and entering $TestWorldName..."
} elseif ($RequireExistingWorld -or $PauseOnJoin) {
    throw "The requested test world does not exist: $worldPath"
} else {
    Write-Host "Launching Echo Warrior $TargetVersion $Loader to the title screen."
}

if (-not $StartupOnly) {
    if (-not $PauseOnJoin) {
        Start-Process -FilePath 'powershell.exe' `
            -ArgumentList @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $focusScript, '-ProjectRoot', $buildRoot) `
            -WindowStyle Hidden
    }
    Push-Location $(if ($Production) { $runDirectory } else { $projectRoot })
    try {
        if ($Production) {
            Write-Host 'Opening the isolated production client for interactive acceptance; close it through the game when finished.'
            & $productionLaunch.java "@$($productionLaunch.argument_file)"
        } else {
            & (Join-Path $wrapperRoot 'gradlew.bat') @gradleArguments
        }
        exit $LASTEXITCODE
    } finally {
        Pop-Location
    }
}

New-Item -ItemType Directory -Path $runDirectory -Force | Out-Null
$latestLog = Join-Path $runDirectory 'logs\latest.log'
$stdoutPath = Join-Path $runDirectory 'automated-client-smoke-gradle.out.log'
$stderrPath = Join-Path $runDirectory 'automated-client-smoke-gradle.err.log'
$crashDirectory = Join-Path $runDirectory 'crash-reports'
$startedAt = Get-Date
$logStartLength = 0L

$gradleProcess = $null
$clientAuditPassed = $false
$launchedProcessIds = [System.Collections.Generic.HashSet[int]]::new()
$launchExecutable = Join-Path $wrapperRoot 'gradlew.bat'
$launchArguments = $gradleArguments
if ($Production) {
    $launchExecutable = $productionLaunch.java
    $launchArguments = @("@`"$($productionLaunch.argument_file)`"")
    Write-Host 'Testing production JARs in an isolated installed client (no development classpath).'
}
try {
    # Retain the launcher console until cleanup finishes; stdout/stderr stay redirected.
    $gradleProcess = Start-Process -FilePath $launchExecutable `
        -ArgumentList $launchArguments `
        -WorkingDirectory $(if ($Production) { $runDirectory } else { $projectRoot }) `
        -NoNewWindow `
        -RedirectStandardOutput $stdoutPath `
        -RedirectStandardError $stderrPath `
        -PassThru
    # Windows PowerShell 5.1 can lose ExitCode for a .bat child after Refresh unless its
    # process handle was opened while alive. Keep the handle; never infer success from a null code.
    $null = $gradleProcess.Handle

    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    $ready = $false
    $gearAcceptance = $Production -and $PreparedProductionLaunch -and $expectsQuickPlayWorld -and
        ($TargetVersion -in @('1.20.1','1.21.1')) -and $productionLaunch.capture_gear -eq $true
    while ([DateTime]::UtcNow -lt $deadline) {
        $gradleProcess.Refresh()
        foreach ($processId in Get-DescendantProcessIds $gradleProcess.Id) {
            [void]$launchedProcessIds.Add($processId)
        }
        if ($gradleProcess.HasExited -and !$gearAcceptance) { break }
        if ($Production -and (Test-Path -LiteralPath $stderrPath)) {
            $earlyFailure = Get-Content -LiteralPath $stderrPath -Raw -ErrorAction SilentlyContinue
            if ($earlyFailure -match "Minecraft game provider couldn't locate the game|Could not find or load main class|Unrecognized option") {
                throw "Production launcher failed before Minecraft initialized: $earlyFailure"
            }
        }
        $clientProcess = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue |
            Where-Object {
                $_.Name -match '^javaw?\.exe$' -and
                $_.CommandLine -match $clientMainPattern -and
                ($_.CommandLine -match $escapedRunDirectory -or
                    $_.CommandLine -match $escapedClientProjectDirectory -or
                    $_.CommandLine -match "--username(?:=|\s)$escapedClientUsername(?:\s|$)")
            } |
            Select-Object -First 1
        if ((Test-Path -LiteralPath $latestLog) -and
            (Get-Item -LiteralPath $latestLog).LastWriteTime -ge $startedAt) {
            $logText = Get-Content -LiteralPath $latestLog -Raw -ErrorAction SilentlyContinue
            if ($null -eq $logText) { $logText = '' }
            if ($logText.Length -ge $logStartLength) {
                $logText = $logText.Substring([int]$logStartLength)
            }
            if ($TargetVersion -eq '1.21.1') {
				$initializationPattern = 'Initializing Echo Warrior .*Minecraft 1\.21\.1'
            } elseif ($TargetVersion -eq '1.20.1') {
                $initializationPattern = Get-1201ClientInitializationPattern
            } else {
				$initializationPattern = 'Echo Warrior is awakening\.'
            }
			$clientInitialized = $logText -match $initializationPattern -and
                $logText -match 'Backend library: LWJGL version'
            $quickPlayReady = -not $expectsQuickPlayWorld -or (
                $logText -match 'Starting integrated minecraft server version' -and
                ($logText -match 'joined the game' -or
                    $logText -match 'logged in with entity id' -or
                    $logText -match 'Local game hosted on port')
            )
			$mouseReleased = -not ($StartupOnly -and $expectsQuickPlayWorld) -or
				$logText -match 'Automated client smoke test opened the pause menu to release the mouse\.'
            if ($gearAcceptance) {
                if ($logText -match 'GEAR ACCEPTANCE FAILED') { throw 'Equipment acceptance failed. Inspect latest.log.' }
                $mouseReleased = $logText -match 'GEAR ACCEPTANCE PASSED'
            }
			if ($clientInitialized -and $quickPlayReady -and $mouseReleased) {
                Start-Sleep -Seconds 5
                foreach ($processId in Get-DescendantProcessIds $gradleProcess.Id) {
                    [void]$launchedProcessIds.Add($processId)
                }
                $ready = $true
                break
            }
        }
        if ($gradleProcess.HasExited) { break }
        Start-Sleep -Milliseconds 500
    }

    if (-not $ready) {
        $stdoutTail = if (Test-Path -LiteralPath $stdoutPath) { (Get-Content -LiteralPath $stdoutPath -Tail 50) -join [Environment]::NewLine } else { '' }
        $stderrTail = if (Test-Path -LiteralPath $stderrPath) { (Get-Content -LiteralPath $stderrPath -Tail 50) -join [Environment]::NewLine } else { '' }
        throw "$TargetVersion $Loader client did not reach the startup checkpoint.`nSTDOUT:`n$stdoutTail`nSTDERR:`n$stderrTail"
    }

    if (!$gearAcceptance -and $Production -and $PreparedProductionLaunch -and $expectsQuickPlayWorld -and $TargetVersion -ne '1.20.1') {
        # 1.20.1 owns a longer interactive suite and requests shutdown itself.
        # Its initial pause checkpoint is not completion of those checks.
        $queue = [string]$productionLaunch.acceptance_queue
        if (-not $queue -or (Split-Path -Parent $queue) -ne $runDirectory -or
                (Test-Path -LiteralPath (Join-Path $queue '00001.json'))) {
            throw 'Automated prepared client needs a fresh owned acceptance queue.'
        }
        [IO.File]::WriteAllText((Join-Path $queue '00001.json'), '{"action":"stop"}', [Text.UTF8Encoding]::new($false))
    }
    if (($TargetVersion -eq '1.20.1' -or ($Production -and $PreparedProductionLaunch)) -and $expectsQuickPlayWorld) {
        # This controller requests vanilla shutdown after the pause checkpoint; allow save/exit.
        $exitDeadline = $deadline
        while (-not $gradleProcess.HasExited -and [DateTime]::UtcNow -lt $exitDeadline) {
            foreach ($processId in Get-DescendantProcessIds $gradleProcess.Id) {
                [void]$launchedProcessIds.Add($processId)
            }
            Start-Sleep -Milliseconds 500
            $gradleProcess.Refresh()
        }
        if (-not $gradleProcess.HasExited -or $gradleProcess.ExitCode -ne 0) {
            throw "$TargetVersion client did not exit normally after its smoke test (exited=$($gradleProcess.HasExited), exitCode=$($gradleProcess.ExitCode))."
        }
    }

    $finalLog = Get-Content -LiteralPath $latestLog -Raw
    if ($null -eq $finalLog) { $finalLog = '' }
    if ($Production -and $PreparedProductionLaunch -and $expectsQuickPlayWorld) {
        if ($TargetVersion -eq '26.3') {
            $shutdown = ($finalLog -split 'Stopping server')[-1]
            $savedWorld = Join-Path $worldPath 'level.dat'
            if ($finalLog -notmatch 'Stopping server' -or
                    @('Saving players', 'Saving worlds', '/minecraft:overworld',
                      '/minecraft:the_nether', '/minecraft:the_end').Where({-not $shutdown.Contains($_)}).Count -gt 0 -or
                    -not (Test-Path -LiteralPath $savedWorld) -or
                    (Get-Item -LiteralPath $savedWorld).LastWriteTime -lt $startedAt) {
                throw '26.3 client did not confirm dimension saves and a newly written level.dat.'
            }
        } elseif ($finalLog -notmatch 'All dimensions are saved') {
            throw 'Prepared production client did not save its integrated world normally.'
        }
    }
    if ($gearAcceptance) {
        if ($finalLog -notmatch 'GEAR CLIENT SELFTEST PASSED' -or $finalLog -notmatch 'GEAR ACCEPTANCE PASSED') {
            throw 'Gear rendering or equipment interaction checkpoint missing.'
        }
        foreach ($frame in @('01-empty', '02-summoner-a', '03-summoner-b', '04-summoner-hidden', '05-world')) {
            $png = Get-Item -LiteralPath (Join-Path $runDirectory "screenshots/gear-$frame.png")
            if ($png.Length -lt 128 -or $png.LastWriteTime -lt $startedAt) { throw "Missing fresh gear screenshot $frame" }
        }
    }
    if (!$gearAcceptance -and $expectsQuickPlayWorld -and $TargetVersion -in @('Current', '26.3', '1.21.1') -and
        $finalLog -notmatch 'GUANDAO PRESENTATION SELFTEST PASSED processor=geckolib5? root=idle-walk packet-order=three') {
        throw "$TargetVersion Guandao animation handoff checkpoint is missing."
    }
    if ($expectsQuickPlayWorld -and $TargetVersion -in @('Current', '26.3') -and $finalLog -notmatch '\[EchoProgressionSelfTest\] PASS') {
        throw 'Mainline progression runtime checkpoint is missing.'
    }
    if ($expectsQuickPlayWorld -and $TargetVersion -eq '26.3' -and
            $finalLog -notmatch 'ECHO PREVIEW CLIENT SELFTEST PASSED heroes=6 instances=12 detached=negative-ids renderer=actual') {
        throw '26.3 detached hero preview regression checkpoint is missing.'
    }
    if (!$gearAcceptance -and $TargetVersion -eq '1.20.1' -and $expectsQuickPlayWorld) {
        if ($finalLog -notmatch 'Client smoke test requesting normal shutdown' -or
            $finalLog -notmatch 'Summoner item model and texture resolved' -or
            $finalLog -notmatch 'All 53 registered item models, textures and names resolved' -or
            $finalLog -notmatch 'VIKING HAMMER CLIENT FEEDBACK PASSED' -or
            $finalLog -notmatch 'EXPLORATION CLIENT SELFTEST PASSED compass=overrides-and-tint grass=biome recycler=72-vertices-and-atlas brushing=renderer' -or
            $finalLog -notmatch 'RECYCLER CLIENT SELFTEST PASSED menu=27-slots deposit=3-diamonds withdraw=conserved lid=open-close fixture=restored' -or
            $finalLog -notmatch 'NETWORK CLIENT SELFTEST PASSED mode=survival' -or
            $finalLog -notmatch 'NETWORK CLIENT SELFTEST PASSED mode=creative' -or
            $finalLog -notmatch 'MENU CLIENT SELFTEST PASSED mode=survival[^\r\n]*relic=preserved accessory=conserved' -or
            $finalLog -notmatch 'MENU CLIENT SELFTEST PASSED mode=creative[^\r\n]*relic=preserved accessory=conserved' -or
            $finalLog -notmatch 'COMPASS HUD SELFTEST PASSED messages=6 pulse=orange-glyphs path=loader-frame inventory=restored' -or
            $finalLog -notmatch 'INVENTORY INSERT CLIENT SELFTEST PASSED mode=creative-catalogue[^\r\n]*sound=3-resolved' -or
            $finalLog -notmatch 'INVENTORY INSERT CLIENT SELFTEST PASSED mode=creative-inventory[^\r\n]*sound=3-resolved' -or
            $finalLog -notmatch 'INVENTORY INSERT CLIENT SELFTEST PASSED mode=survival[^\r\n]*sound=3-resolved' -or
            $finalLog -notmatch 'All dimensions are saved') {
            throw '1.20.1 client shutdown/save checkpoint is missing.'
        }
        foreach ($deletionCase in @('catalogue-shift-delete', 'cursor-to-catalogue', 'trash-single',
                'trash-shift-clear', 'cursor-screen-close', 'q-drop-retained', 'inventory-shift-retained',
                'hotbar-preset-overwrite', 'outside-drop-retained', 'unproven-request-retained',
                'partial-scan-retained', 'nested-container-delete')) {
            if ($finalLog -notmatch ('CREATIVE DESTRUCTION CLIENT SELFTEST PASSED case=' + $deletionCase + ' authority=verified[^\r\n]*entities=verified')) {
                throw "1.20.1 creative destruction checkpoint is missing: $deletionCase"
            }
        }
        foreach ($heroCase in @('ROMAN_LEGIONARY', 'AZTEC_WARRIOR', 'EGYPTIAN_ARCHER', 'GUANDAO_WARRIOR', 'JAPANESE_SAMURAI', 'VIKING_BERSERKER')) {
            if ($finalLog -notmatch ('HERO MENU CLIENT SELFTEST PASSED hero=' + $heroCase + ' summon=real[^\r\n]*preview-clock=40-ticks-detached[^\r\n]*combat=actual-ai-hit shift-icon=gui-only')) {
                throw "1.20.1 hero menu checkpoint is missing: $heroCase"
            }
        }
        if ($finalLog -notmatch 'GUANDAO PRESENTATION SELFTEST PASSED processor=geckolib root=idle-walk packet-order=three particles=per-entity-flame-and-sparks preview=no-world-emission') {
            throw '1.20.1 Guandao animation/particle regression checkpoint is missing.'
        }
        foreach ($bookCase in @('tutorial-main', 'tutorial-offhand', 'knowledge-main', 'knowledge-offhand')) {
            if ($finalLog -notmatch ('BOOKS CLIENT SELFTEST PASSED case=' + $bookCase + ' source=server-snapshot')) {
                throw "1.20.1 book checkpoint is missing: $bookCase"
            }
        }
    }
    if ($finalLog.Length -ge $logStartLength) {
        $finalLog = $finalLog.Substring([int]$logStartLength)
    }
    $unexpectedErrorLog = $finalLog
    if ($Production -and $TargetVersion -eq '1.21.1' -and $Loader -eq 'Fabric') {
        $verifiedPetHome1211Hash = @($productionLaunch.artifacts.PSObject.Properties.Value) |
            Where-Object { $_ -ceq 'e42894ad07d7417637cf83858fa64a4854c9143f3c34618c9caba2792e98c45e' } |
            Select-Object -First 1
        $unexpectedErrorLog = Remove-KnownPetHome1211ClientDataFixerErrors `
            -LogText $unexpectedErrorLog -VerifiedArtifactSha256 $verifiedPetHome1211Hash
    }
    if ($TargetVersion -eq '1.20.1') {
        $unexpectedErrorLog = Remove-Known1201OfflineAuthenticationError $unexpectedErrorLog
        if ($Production -and $Loader -eq 'Fabric') {
            $verifiedPetHomeHash = @($productionLaunch.artifacts.PSObject.Properties.Value) |
                Where-Object { Test-PinnedPetHome1201FabricHash $_ } |
                Select-Object -First 1
            $beforePetHome = $unexpectedErrorLog
            $unexpectedErrorLog = Remove-KnownPetHome1201ClientDataFixerErrors `
                -LogText $unexpectedErrorLog -VerifiedArtifactSha256 $verifiedPetHomeHash
            if ($beforePetHome -cne $unexpectedErrorLog) {
                Write-Warning "Known Pet Home 1.20.1 Fabric data-fixer diagnostics retained in latest.log (SHA-256 $verifiedPetHomeHash)."
            }
        }
    } else {
        # Preserve the existing high-version policy; the isolated production 1.20.1
        # client only permits the exact offline-authlib 401 pair above.
        $unexpectedErrorLog = $unexpectedErrorLog `
            -replace '(?m)^.*No data fixer registered for echo_warrior:(?:roman_legionary_echo|aztec_warrior_echo|guandao_warrior_echo|japanese_samurai_echo|egyptian_archer_echo|egyptian_archer_arrow|viking_berserker_echo)\r?\n?', '' `
            -replace '(?m)^.*Failed to fetch user properties\r?\n?', '' `
            -replace '(?m)^.*Failed to fetch Realms feature flags\r?\n?', ''
    }
    if ($unexpectedErrorLog -match '\[(?:[^]]+/)?(?:ERROR|FATAL)\]') {
        throw "$TargetVersion $Loader client log contains an ERROR or FATAL entry."
    }
    $newCrash = Get-ChildItem -LiteralPath $crashDirectory -File -ErrorAction SilentlyContinue |
        Where-Object { $_.LastWriteTime -ge $startedAt } | Select-Object -First 1
    if ($newCrash) { throw "$TargetVersion $Loader client produced crash report $($newCrash.FullName)." }
    Write-Host "Echo Warrior $TargetVersion $Loader client startup smoke test passed."
    $clientAuditPassed = $true
}
finally {
    if ($gradleProcess) {
        foreach ($processId in Get-DescendantProcessIds $gradleProcess.Id) {
            [void]$launchedProcessIds.Add($processId)
        }
    }
    # Only descendants observed from our launch are owned. Matching a run directory
    # alone is not permission to stop a different client the author has just opened.
    foreach ($processId in @($launchedProcessIds) | Sort-Object -Descending) {
        Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
    }
    if ($gradleProcess) {
        $gradleProcess.Refresh()
        if (-not $gradleProcess.HasExited -and -not $gradleProcess.WaitForExit(20000)) {
            Stop-Process -Id $gradleProcess.Id -Force -ErrorAction SilentlyContinue
        }
        $gradleProcess.Dispose()
    }
    $cleanupDeadline = [DateTime]::UtcNow.AddSeconds(10)
    do {
        $remaining = @($launchedProcessIds | Where-Object {
            Get-Process -Id $_ -ErrorAction SilentlyContinue
        })
        if ($remaining.Count -eq 0) { break }
        Start-Sleep -Milliseconds 200
    } while ([DateTime]::UtcNow -lt $cleanupDeadline)
    if ($remaining.Count -gt 0) {
        throw "Client cleanup failed; launched process IDs are still running: $($remaining -join ', ')"
    }
    Write-Host "Closed every process launched by the $TargetVersion $Loader client smoke test."
}
if ($Production -and $clientAuditPassed) {
    # A report is only successful after both gameplay/log auditing and owned-process cleanup.
    $productionLaunch | Add-Member -NotePropertyName passed -NotePropertyValue $true
    $productionLaunch | Add-Member -NotePropertyName cleanup_passed -NotePropertyValue $true
    $productionLaunch | Add-Member -NotePropertyName completed_at -NotePropertyValue ([DateTime]::UtcNow.ToString('o'))
    $productionLaunch | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $runDirectory 'report.json') -Encoding UTF8
}
