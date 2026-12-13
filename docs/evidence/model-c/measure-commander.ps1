param(
    [ValidateSet('pilot','matrix','witness','corrected')][string] $Phase = 'matrix',
    [ValidateRange(2,24)][int] $Samples = 8,
    [string] $OutputRoot = 'generated/model-c-commander'
)
$ErrorActionPreference = 'Stop'
$folder = Join-Path $OutputRoot $Phase
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$population = Get-Content -Raw 'docs/evidence/model-c/commander-populations.json' | ConvertFrom-Json -AsHashtable
$simple = Get-Content -Raw 'docs/evidence/model-c/shock.json' | ConvertFrom-Json -AsHashtable
$duel = @()
for ($seat=0; $seat -lt 2; $seat++) {
    $basics = foreach ($entry in $population.basicLands[$seat].GetEnumerator()) { @($entry.Key) * $entry.Value }
    $duel += ,(@($basics) + @($population.singletons[$seat]))
}
$fullLibrary = for ($seat=0; $seat -lt 2; $seat++) { ,($duel[$seat] + $population.commanders[$seat]) }
$pod = $duel + $duel
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$mode,$seed,$count,$traces=1) {
    $request = [ordered]@{decks=$duel; engineSeed=$seed; policySeed=($seed+10000); samples=$count
        turns=16; actions=1600; seconds=50; traces=$traces; variant='EXTENDED'; recordTrajectories=$true}
    switch ($mode) {
        'simple' { $request.decks = $simple.decks }
        'full' { $request.decks = @($fullLibrary) }
        'duel' { $request.commanders = $population.commanders }
        default {
            $request.decks = $pod
            $request.commanders = $population.commanders + $population.commanders
        }
    }
    if ($request.commanders) {
        $request.entryEvidence = @{producer='Krenko, Mob Boss'; consumer='Impact Tremors'; token='Goblin Token'
            includeProducerLifecycle=$true}
    }
    if ($mode -eq 'long') {
        $request.turns=32; $request.actions=2800
    }
    if ($mode -eq 'guided') { $request.preference='PRIORITY_RETRY' }
    if ($mode -eq 'branch') {
        $request.allocation=@{rule='RANDOM'; seed=201000; shortTurns=4; groupSize=4; continueCount=2
            branchesPerCheckpoint=2; suffixSeed=211000; captureBranchTransactions=$true}
    }
    $inputPath = Join-Path $folder "request-$label.json"
    $request | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add((Join-Path $folder "run-$label.json"))
}

if ($Phase -ne 'witness') { Add-Run 'warmup' 'simple' 176000 4 0 }
if ($Phase -eq 'pilot') {
    foreach ($mode in 'simple','duel','pod','long') { Add-Run "pilot-$mode" $mode 181000 4 }
} elseif ($Phase -eq 'witness') {
    Add-Run 'krenko-token' 'long' 182002 1
    Add-Run 'sledder-target-rejection' 'long' 182001 1
} elseif ($Phase -eq 'corrected') {
    foreach ($mode in 'pod','long') { Add-Run "A-$mode" $mode 181000 $Samples }
    foreach ($mode in 'long','pod') { Add-Run "B-$mode" $mode 182000 $Samples }
    Add-Run 'sledder-target-preserved' 'long' 182001 1
} else {
    foreach ($mode in 'simple','full','duel','pod','long','guided') { Add-Run "A-$mode" $mode 181000 $Samples }
    foreach ($mode in 'guided','long','pod','duel','full','simple') { Add-Run "B-$mode" $mode 182000 $Samples }
    Add-Run 'pod-branch' 'branch' 181000 4
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
