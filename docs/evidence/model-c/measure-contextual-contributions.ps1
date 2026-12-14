param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [string] $OutputRoot = 'generated/model-c-contextual'
)
$ErrorActionPreference = 'Stop'
$folder = Join-Path $OutputRoot $Phase
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$opponent = @( (Get-Content docs/evidence/model-c/interaction-populations.json -Raw | ConvertFrom-Json).opponent )
$arms = [ordered]@{
    'fodder-tremors' = @('Dragon Fodder', 'Impact Tremors')
    'outburst-tremors' = @('Hordeling Outburst', 'Impact Tremors')
    'fodder-oriflamme' = @('Dragon Fodder', 'Goblin Oriflamme')
}
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run([string] $Label, [string] $Arm, [int] $Samples, [long] $Seed) {
    $producer, $payoff = $arms[$Arm]
    $deck = (@('Mountain') * 15) + @('Evolving Wilds') + (@($producer) * 3) + (@($payoff) * 3) +
        @('Mogg Fanatic', 'Mogg Fanatic', 'Spark Elemental', 'Spark Elemental', 'Goblin Arsonist', 'Goblin Piker')
    $request = [ordered]@{
        decks = @($deck, $opponent); engineSeed = $Seed; policySeed = ($Seed + 10000)
        samples = $Samples; turns = 26; actions = 1250; seconds = 60; variant = 'EXTENDED'
        traces = $Samples; recordTrajectories = $true
        entryEvidence = @{ producer = $producer; consumer = 'Impact Tremors'; token = 'Goblin Token'; includeProducerLifecycle = $true }
    }
    $inputFile = Join-Path $folder "request-$Label-$Arm.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputFile -Encoding utf8NoBOM
    $pairs.Add($inputFile)
    $pairs.Add((Join-Path $folder "run-$Label-$Arm.json"))
}

if ($Phase -eq 'pilot') {
    foreach ($arm in $arms.Keys) { Add-Run 'pilot' $arm 8 270000 }
} else {
    foreach ($arm in $arms.Keys) { Add-Run 'A' $arm 16 271000 }
    $reversed = @($arms.Keys)
    [Array]::Reverse($reversed)
    foreach ($arm in $reversed) { Add-Run 'B' $arm 16 272000 }
}
& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
