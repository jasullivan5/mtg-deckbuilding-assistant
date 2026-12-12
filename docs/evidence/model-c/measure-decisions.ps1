param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Seconds = 6,
    [int] $AuditSamples = 32,
    [string] $OutputRoot = 'generated/model-c-decisions'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$pairs = [Collections.Generic.List[string]]::new()
$approaches = 'fresh','turn','decision'

function Add-Run($label,$deck,$approach,$count,$time,$batch,$traces,$futures=2) {
    $engineSeed = switch ($batch) { 'A' { 72000 } 'B' { 73000 } default { 71000 } }
    $request = [ordered]@{decks=@($populations.seat1[$deck],$populations.opponent); engineSeed=$engineSeed
        policySeed=($engineSeed+10000); samples=$count; turns=20; actions=960; seconds=$time
        variant='EXTENDED'; traces=$traces; recordTrajectories=$true}
    if ($approach -ne 'fresh') {
        $request.allocation = @{rule='RANDOM'; seed=($engineSeed+20000); groupSize=8; continueCount=2; shortTurns=8
            branchesPerCheckpoint=$futures; suffixSeed=($engineSeed+30000); captureBranchTransactions=$true}
        if ($approach -eq 'decision') { $request.allocation.decisionSeed = $engineSeed+40000 }
    }
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

Add-Run 'warmup' 'both' 'fresh' 8 30 'pilot' 0
if ($Phase -eq 'pilot') {
    foreach ($approach in $approaches) { Add-Run "pilot-$approach" 'both' $approach 16 30 'pilot' 0 }
} else {
    $rotation=0
    foreach ($batch in 'A','B') {
        $decks = if ($batch -eq 'A') { 'neither','both' } else { 'both','neither' }
        foreach ($deck in $decks) {
            for ($index=0; $index -lt $approaches.Count; $index++) {
                $approach=$approaches[($index+$rotation)%$approaches.Count]
                Add-Run "time-$batch-$deck-$approach" $deck $approach 10000 $Seconds $batch 0
            }
            $rotation++
        }
        Add-Run "audit-$batch-turn" 'both' 'turn' $AuditSamples 45 $batch 2
        Add-Run "audit-$batch-decision" 'both' 'decision' $AuditSamples 45 $batch 2 3
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
