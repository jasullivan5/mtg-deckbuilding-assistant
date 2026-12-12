param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Seconds = 6,
    [int] $AuditSamples = 24,
    [string] $OutputRoot = 'generated/model-c-allocation'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$pairs = [Collections.Generic.List[string]]::new()
$policies = 'short','long','random','visible'

function Add-Run($label,$deck,$policy,$count,$time,$batch,$traces) {
    $engineSeed = switch ($batch) { 'A' { 50000 } 'B' { 51000 } default { 52000 } }
    $allocationSeed = $engineSeed + 20000
    $turns = if ($policy -eq 'short') { 8 } else { 20 }
    $request = [ordered]@{decks=@($populations.seat1[$deck],$populations.opponent); engineSeed=$engineSeed
        policySeed=($engineSeed+10000); samples=$count; turns=$turns; actions=960; seconds=$time
        variant='EXTENDED'; traces=$traces; recordTrajectories=$true}
    if ($policy -in 'random','visible') {
        $rule = if ($policy -eq 'random') { 'RANDOM' } else { 'VISIBLE_CREATURES' }
        $request.allocation = @{rule=$rule; seed=$allocationSeed; groupSize=8; continueCount=2; shortTurns=8}
    }
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

switch ($Phase) {
    'pilot' {
        Add-Run 'warm-short' 'both' 'short' 8 30 'pilot' 0
        foreach ($policy in $policies) { Add-Run "pilot-$policy" 'both' $policy 16 30 'pilot' 0 }
    }
    'matrix' {
        Add-Run 'warm-long' 'both' 'long' 12 30 'pilot' 0
        $rotation=0
        foreach ($batch in 'A','B') {
            $decks = if ($batch -eq 'A') { 'neither','both' } else { 'both','neither' }
            foreach ($deck in $decks) {
                for ($index=0; $index -lt $policies.Count; $index++) {
                    $policy=$policies[($index+$rotation)%$policies.Count]
                    Add-Run "time-$batch-$deck-$policy" $deck $policy 10000 $Seconds $batch 0
                }
                $rotation++
            }
        }
        foreach ($batch in 'A','B') {
            foreach ($policy in 'long','random','visible') {
                Add-Run "audit-$batch-both-$policy" 'both' $policy $AuditSamples 45 $batch 2
            }
        }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
