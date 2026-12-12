param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Seconds = 6,
    [int] $Branches = 2,
    [int] $AuditSamples = 24,
    [string] $OutputRoot = 'generated/model-c-branching'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$pairs = [Collections.Generic.List[string]]::new()
$approaches = 'fresh','single','branched'

function Add-Run($label,$deck,$approach,$count,$time,$batch,$traces,$futures=2) {
    $engineSeed = switch ($batch) { 'A' { 65000 } 'B' { 66000 } default { 67000 } }
    $request = [ordered]@{decks=@($populations.seat1[$deck],$populations.opponent); engineSeed=$engineSeed
        policySeed=($engineSeed+10000); samples=$count; turns=20; actions=960; seconds=$time
        variant='EXTENDED'; traces=$traces; recordTrajectories=$true}
    if ($approach -ne 'fresh') {
        $request.allocation = @{rule='RANDOM'; seed=($engineSeed+20000); groupSize=8; continueCount=2; shortTurns=8}
        if ($approach -eq 'branched') {
            $request.allocation.branchesPerCheckpoint = $futures
            $request.allocation.suffixSeed = $engineSeed+30000
        }
    }
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}
Add-Run 'warmup' 'both' 'fresh' 8 30 'pilot' 0
if ($Phase -eq 'pilot') {
    Add-Run 'pilot-single' 'both' 'single' 16 30 'pilot' 0
    Add-Run 'pilot-two' 'both' 'branched' 16 30 'pilot' 0 2
    Add-Run 'pilot-three' 'both' 'branched' 16 30 'pilot' 0 3
} else {
    $rotation=0
    foreach ($batch in 'A','B') {
        $decks = if ($batch -eq 'A') { 'neither','both' } else { 'both','neither' }
        foreach ($deck in $decks) {
            for ($index=0; $index -lt $approaches.Count; $index++) {
                $approach=$approaches[($index+$rotation)%$approaches.Count]
                Add-Run "time-$batch-$deck-$approach" $deck $approach 10000 $Seconds $batch 0 $Branches
            }
            $rotation++
        }
        foreach ($approach in 'single','branched') {
            Add-Run "audit-$batch-both-$approach" 'both' $approach $AuditSamples 45 $batch 2 $Branches
        }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
