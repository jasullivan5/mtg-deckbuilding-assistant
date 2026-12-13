param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [ValidateSet(16,32,48)][int] $Samples = 32,
    [string] $OutputRoot = 'generated/model-c-death'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$population = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$opponent = @($population.opponent | ForEach-Object { if ($_ -eq 'Mogg Fanatic') { 'Goblin Piker' } else { $_ } })
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$config,$count,$seed,$traces) {
    $outlet = if ($config -in 'outlet','both') { 'Mogg Fanatic' } else { 'Raging Goblin' }
    $payoff = if ($config -in 'payoff','both') { 'Zulaport Cutthroat' } else { 'Child of Night' }
    $deck = (@('Mountain') * 8) + (@('Swamp') * 8) + (@($outlet) * 3) + (@($payoff) * 3) +
        @('Goblin Arsonist','Goblin Arsonist','Doomed Dissenter','Doomed Dissenter','Shock','Goblin Piker')
    $request = [ordered]@{decks=@($deck,$opponent); engineSeed=$seed; policySeed=($seed+10000)
        samples=$count; turns=20; actions=960; seconds=75; variant='EXTENDED'; traces=$traces; recordTrajectories=$true
        entryEvidence=@{producer=$outlet; consumer=$payoff; token='Zombie Token'; includeProducerLifecycle=$true}}
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

Add-Run 'warmup' 'both' 4 95000 0
if ($Phase -eq 'pilot') {
    foreach ($config in 'neither','outlet','payoff','both') { Add-Run "pilot-$config" $config 8 95000 8 }
} else {
    # Sixteen is the current detailed-trace limit. Every start keeps a verified replay.
    for ($offset = 0; $offset -lt $Samples; $offset += 16) {
        foreach ($config in 'neither','outlet','payoff','both') { Add-Run "A-$config-$offset" $config 16 (96000+$offset) 16 }
        foreach ($config in 'both','payoff','outlet','neither') { Add-Run "B-$config-$offset" $config 16 (97000+$offset) 16 }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
