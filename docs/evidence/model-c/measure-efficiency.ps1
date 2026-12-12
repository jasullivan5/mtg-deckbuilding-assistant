param(
    [ValidateSet('pilot','matrix')][string] $Phase = 'matrix',
    [ValidateRange(1,10000)][int] $Samples = 96,
    [ValidateRange(1,300)][int] $Seconds = 5,
    [string] $OutputRoot = "generated/model-c-efficiency"
)
$ErrorActionPreference = 'Stop'
$folder = "$OutputRoot/$Phase"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$pairs = [Collections.Generic.List[string]]::new()
$variants = 'REFERENCE','EFFICIENCY','COVERAGE','COMBINED'

function Add-Run($label, $deck, $variant, $count, $time, $traceCount, $batch, $audit) {
    $request = Get-Content "docs/evidence/model-c/$deck.json" -Raw | ConvertFrom-Json -AsHashtable
    $request.variant = $variant
    $request.samples = $count
    $request.seconds = $time
    $request.traces = $traceCount
    $request.recordTrajectories = $true
    $request.auditOffers = $audit
    if ($batch -eq 'B') {
        $request.engineSeed += 1000
        $request.policySeed += 1000
    }
    $inputPath = "$folder/request-$label.json"
    $request | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $inputPath -Encoding utf8
    $pairs.Add($inputPath)
    $pairs.Add("$folder/run-$label.json")
}

foreach ($variant in $variants) {
    Add-Run "warm-$variant" 'shock' $variant 16 30 0 'A' $false
}
if ($Phase -eq 'pilot') {
    Add-Run 'audit-shock' 'shock' 'COMBINED' 16 30 1 'A' $true
    Add-Run 'audit-bolt' 'bolt' 'COMBINED' 16 30 1 'B' $true
} else {
    $rotation = 0
    foreach ($budget in 'fixed','time') {
        foreach ($batch in 'A','B') {
            $decks = if ($batch -eq 'A') { 'shock','bolt' } else { 'bolt','shock' }
            foreach ($deck in $decks) {
                for ($index = 0; $index -lt $variants.Count; $index++) {
                    $variant = $variants[($index + $rotation) % $variants.Count]
                    if ($budget -eq 'fixed') {
                        Add-Run "$budget-$batch-$deck-$variant" $deck $variant $Samples 45 1 $batch $false
                    } else {
                        Add-Run "$budget-$batch-$deck-$variant" $deck $variant 10000 $Seconds 0 $batch $false
                    }
                }
                $rotation++
            }
        }
    }
}

& "$env:JAVA_HOME/bin/java.exe" -Xmx1g '-XX:ActiveProcessorCount=4' -cp 'build/install/mtg-assistant/lib/*' docs/evidence/model-c/RunMatrix.java @pairs
exit $LASTEXITCODE
