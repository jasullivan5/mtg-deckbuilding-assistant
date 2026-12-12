param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Seconds = 8,
    [int] $AuditSamples = 24,
    [string] $OutputRoot = 'generated/model-c-transfer'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$producers = [ordered]@{fodder='Dragon Fodder'; command="Krenko's Command"; outburst='Hordeling Outburst'}
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$config,$approach,$count,$time,$seed,$traces) {
    $producer = $producers[$config]
    $deck = @($populations.seat1.both | ForEach-Object {
        if ($_ -eq 'Goblin Instigator') { $producer }
        elseif ($_ -eq 'Dragon Fodder') { 'Goblin Piker' }
        else { $_ }
    })
    $request = [ordered]@{decks=@($deck,$populations.opponent); engineSeed=$seed; policySeed=($seed+10000)
        samples=$count; turns=20; actions=960; seconds=$time; variant='EXTENDED'; traces=$traces; recordTrajectories=$true
        entryEvidence=@{producer=$producer; consumer='Impact Tremors'; token='Goblin Token'}}
    if ($approach -eq 'informed') {
        $request.allocation = @{rule='VISIBLE_PERMANENT'; visiblePermanent='Impact Tremors'; seed=($seed+20000)
            groupSize=8; continueCount=2; shortTurns=8}
    }
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

Add-Run 'warmup' 'fodder' 'fresh' 8 30 81000 0
if ($Phase -eq 'pilot') {
    Add-Run 'pilot-command-fresh' 'command' 'fresh' 12 30 81000 0
    Add-Run 'pilot-command-informed' 'command' 'informed' 12 30 81000 0
    Add-Run 'pilot-outburst-informed' 'outburst' 'informed' 12 30 81000 0
} else {
    $rotation = 0
    foreach ($batch in 'A','B') {
        $seed = if ($batch -eq 'A') { 82000 } else { 83000 }
        $configs = if ($batch -eq 'A') { 'fodder','command','outburst' } else { 'outburst','command','fodder' }
        foreach ($config in $configs) {
            $order = if ($rotation % 2 -eq 0) { 'fresh','informed' } else { 'informed','fresh' }
            foreach ($approach in $order) {
                Add-Run "time-$batch-$config-$approach" $config $approach 10000 $Seconds $seed 0
            }
            $rotation++
        }
    }
    foreach ($config in 'command','outburst') {
        foreach ($approach in 'fresh','informed') {
            Add-Run "audit-$config-$approach" $config $approach $AuditSamples 45 84000 2
        }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
