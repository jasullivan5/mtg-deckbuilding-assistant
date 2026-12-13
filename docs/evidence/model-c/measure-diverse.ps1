param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Samples = 32,
    [string] $OutputRoot = 'generated/model-c-diverse'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$producers = [ordered]@{outburst='Hordeling Outburst'; warboss='Legion Warboss'; krenko='Krenko, Mob Boss'}
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$config,$count,$seed,$traces) {
    $producer = $producers[$config]
    $deck = @($populations.seat1.both | ForEach-Object {
        if ($_ -eq 'Goblin Instigator') { $producer }
        elseif ($_ -eq 'Dragon Fodder') { 'Goblin Piker' }
        else { $_ }
    })
    $request = [ordered]@{decks=@($deck,$populations.opponent); engineSeed=$seed; policySeed=($seed+10000)
        samples=$count; turns=20; actions=960; seconds=60; variant='EXTENDED'; traces=$traces; recordTrajectories=$true
        entryEvidence=@{producer=$producer; consumer='Impact Tremors'; token='Goblin Token'; includeProducerLifecycle=$true}}
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

Add-Run 'warmup' 'outburst' 8 88000 0
if ($Phase -eq 'pilot') {
    foreach ($config in $producers.Keys) { Add-Run "pilot-$config" $config 12 88000 0 }
} else {
    foreach ($config in 'outburst','warboss','krenko') { Add-Run "A-$config" $config $Samples 89000 2 }
    foreach ($config in 'krenko','warboss','outburst') { Add-Run "B-$config" $config $Samples 90000 2 }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
