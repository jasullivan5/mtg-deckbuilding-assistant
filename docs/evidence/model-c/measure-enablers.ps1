param(
    [ValidateSet('pilot','matrix','witness')][string] $Phase = 'matrix',
    [int] $Samples = 48,
    [string] $OutputRoot = 'generated/model-c-enablers'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$populations = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$config,$count,$seed,$traces) {
    $producer = if ($config -in 'producer','both') { 'Krenko, Mob Boss' } else { 'Hill Giant' }
    $enabler = if ($config -in 'enabler','both') { 'Fervor' } else { 'Raid Bombardment' }
    $deck = @($populations.seat1.both | ForEach-Object {
        if ($_ -eq 'Goblin Instigator') { $producer }
        elseif ($_ -in 'Spark Elemental','Goblin Arsonist') { $enabler }
        elseif ($_ -eq 'Dragon Fodder') { 'Goblin Piker' }
        else { $_ }
    })
    $request = [ordered]@{decks=@($deck,$populations.opponent); engineSeed=$seed; policySeed=($seed+10000)
        samples=$count; turns=20; actions=960; seconds=75; variant='EXTENDED'; traces=$traces; recordTrajectories=$true
        entryEvidence=@{producer=$producer; consumer='Impact Tremors'; token='Goblin Token'; includeProducerLifecycle=$true
            contextPermanent='Fervor'}}
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

if ($Phase -eq 'witness') {
    # Retrospective replays of two matrix histories with a solo token attack and observed Raid damage.
    foreach ($seed in 94003,94007) { Add-Run "witness-$seed-producer" 'producer' 1 $seed 1 }
} elseif ($Phase -eq 'pilot') {
    Add-Run 'warmup' 'both' 8 92000 0
    foreach ($config in 'neither','enabler','producer','both') { Add-Run "pilot-$config" $config 16 92000 0 }
} else {
    Add-Run 'warmup' 'both' 8 92000 0
    foreach ($config in 'neither','enabler','producer','both') { Add-Run "A-$config" $config $Samples 93000 2 }
    foreach ($config in 'both','producer','enabler','neither') { Add-Run "B-$config" $config $Samples 94000 2 }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
