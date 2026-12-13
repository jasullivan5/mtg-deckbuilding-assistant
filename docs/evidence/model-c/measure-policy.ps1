param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [int] $Samples = 24,
    [string] $OutputRoot = 'generated/model-c-policy'
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$population = Get-Content 'docs/evidence/model-c/interaction-populations.json' -Raw | ConvertFrom-Json -AsHashtable
$policy = @{reference='UNFRAMED'; target='PAYMENT_AWARE_TARGET'; priority='PRIORITY_RETRY'}
$pairs = [Collections.Generic.List[string]]::new()

function Add-Run($label,$config,$mode,$count,$seed,$traces) {
    if ($config -in 'payoff','both') {
        $outlet = if ($config -eq 'both') { 'Mogg Fanatic' } else { 'Raging Goblin' }
        $deck = (@('Mountain') * 8) + (@('Swamp') * 8) + (@($outlet) * 3) + (@('Zulaport Cutthroat') * 3) +
            @('Goblin Arsonist','Goblin Arsonist','Doomed Dissenter','Doomed Dissenter','Shock','Goblin Piker')
        $opponent = @($population.opponent | ForEach-Object { if ($_ -eq 'Mogg Fanatic') { 'Goblin Piker' } else { $_ } })
        $evidence = @{producer='Mogg Fanatic'; consumer='Zulaport Cutthroat'; token='Zombie Token'; includeProducerLifecycle=$true
            includeDeathTransactions=$true}
    } else {
        $producer = if ($config -eq 'krenko') { 'Krenko, Mob Boss' } else { 'Hordeling Outburst' }
        $deck = @($population.seat1.both | ForEach-Object {
            if ($_ -eq 'Goblin Instigator') { $producer }
            elseif ($_ -eq 'Dragon Fodder') { 'Goblin Piker' }
            else { $_ }
        })
        $opponent = $population.opponent
        $evidence = @{producer=$producer; consumer='Impact Tremors'; token='Goblin Token'; includeProducerLifecycle=$true}
    }
    $request = [ordered]@{decks=@($deck,$opponent); engineSeed=$seed; policySeed=($seed+10000); preference=$policy[$mode]
        samples=$count; turns=20; actions=960; seconds=60; variant='EXTENDED'; traces=$traces; recordTrajectories=$true
        entryEvidence=$evidence}
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

Add-Run 'warmup' 'both' 'reference' 8 98000 0
$rotation=0
if ($Phase -eq 'pilot') {
    foreach ($config in 'both','krenko') {
        foreach ($mode in 'reference','target','priority') { Add-Run "pilot-$config-$mode" $config $mode 8 98000 0 }
    }
} else {
    foreach ($batch in 'A','B') {
        $seed = if ($batch -eq 'A') { 99000 } else { 100000 }
        $configs = if ($batch -eq 'A') { 'both','payoff','krenko','outburst' } else { 'outburst','krenko','payoff','both' }
        foreach ($config in $configs) {
            $order = 'reference','target','priority'
            for ($index=0; $index -lt 3; $index++) {
                $mode = $order[($index+$rotation)%3]
                Add-Run "$batch-$config-$mode" $config $mode $Samples $seed 2
            }
            $rotation++
        }
    }
    Add-Run 'reference-check' 'both' 'reference' 1 96002 1
    Add-Run 'witness-self-reference' 'both' 'reference' 1 96007 1
    Add-Run 'witness-self-target' 'both' 'target' 1 96007 1
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
