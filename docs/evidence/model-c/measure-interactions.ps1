param(
    [ValidateSet('pilot','matrix','replay')][string] $Phase = 'matrix',
    [int] $LongTurns = 20,
    [int] $Samples = 48,
    [int] $Seconds = 5,
    [string] $OutputRoot = 'generated/model-c-interactions'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$pairs = [Collections.Generic.List[string]]::new()
function Add-Run($label,$deck,$turns,$count,$time,$batch,$variant,$traces,$offset=0) {
    $engineSeed = if ($batch -eq 'A') { 30000 } else { 31000 }
    $engineSeed += $offset
    $opponent = if ($Phase -eq "pilot") { $populations.pilotOpponent } else { $populations.opponent }
    $request = [ordered]@{decks=@($populations.seat1[$deck],$opponent); engineSeed=$engineSeed
        policySeed=($engineSeed+10000); samples=$count; turns=$turns; actions=960; seconds=$time
        variant=$variant; traces=$traces; recordTrajectories=$true}
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

if ($Phase -eq 'pilot') {
    Add-Run 'pilot-short' 'both' 8 20 30 'A' 'COMBINED' 1
    Add-Run 'pilot-long' 'both' $LongTurns 20 30 'A' 'COMBINED' 1
} elseif ($Phase -eq 'replay') {
    $reference = Get-Content "$OutputRoot/matrix/run-fixed-B-both-$LongTurns.json" -Raw | ConvertFrom-Json -AsHashtable
    $candidates = $reference.trajectories | Where-Object {
        $_.spells['Goblin Instigator'] -gt 0 -and $_.damageSources['Impact Tremors'] -gt 0
    } | Sort-Object @{Expression={$_.damageSources['Impact Tremors']};Descending=$true},sample | Select-Object -First 4
    foreach ($row in $candidates) {
        Add-Run "replay-B-$($row.sample)" 'both' $LongTurns 1 30 'B' 'EXTENDED' 1 $row.sample
    }
} else {
    Add-Run 'warmup' 'both' 8 12 30 'B' 'EXTENDED' 0
    foreach ($batch in 'A','B') {
        $names = if ($batch -eq 'A') { 'neither','tremors','instigator','both' } else { 'both','instigator','tremors','neither' }
        foreach ($deck in $names) {
            $horizons = if ($batch -eq 'A') { 8,$LongTurns } else { $LongTurns,8 }
            foreach ($turns in $horizons) {
                Add-Run "fixed-$batch-$deck-$turns" $deck $turns $Samples 45 $batch 'EXTENDED' 1
            }
        }
        Add-Run "reference-$batch-both-$LongTurns" 'both' $LongTurns $Samples 45 $batch 'COMBINED' 1
        foreach ($deck in 'neither','both') {
            foreach ($turns in 8,$LongTurns) {
                Add-Run "time-$batch-$deck-$turns" $deck $turns 10000 $Seconds $batch 'EXTENDED' 0
            }
        }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
