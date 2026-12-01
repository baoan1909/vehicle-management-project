param(
    [ValidateRange(1, 99)][int]$Batch = 5,
    [switch]$Smoke, [switch]$FullRegression, [switch]$FixtureOnly, [switch]$ControlOnly, [int]$CaseLimit = 0,
    [string]$ResumeFrom = '', [string]$CaseIdsFile = '', [string]$ModelRegistry = ''
)
$ErrorActionPreference = 'Stop'
if ($ControlOnly -and ($FixtureOnly -or -not $CaseIdsFile -or $ResumeFrom -or $Batch -ne 7)) {
    throw 'ControlOnly requires Batch7, an explicit CaseIdsFile, no FixtureOnly and no resume.'
}
$backendPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\..')).Path
Set-Location -LiteralPath $backendPath
# Parse only Google configuration; never execute .env or print secret values.
$environmentFile = Join-Path $backendPath '.env'
if (Test-Path -LiteralPath $environmentFile) {
    foreach ($line in Get-Content -LiteralPath $environmentFile -Encoding UTF8) {
        if ($line -match '^\s*(GEMINI_(?:API_KEY|PROJECT_ID)(?:_\d+)?|GEMINI_BASE_URL)\s*=\s*(.*)$') {
            [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim().Trim('"').Trim("'"), 'Process')
        }
    }
}
$cohortName = 'batch-{0:d2}-{1}' -f $Batch, [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ')
$outputGroup = if ($FixtureOnly) { 'ai-knowledge-fixture' } elseif ($ControlOnly) { 'ai-knowledge-controls' } else { 'ai-knowledge-live' }
$outputPath = Join-Path $backendPath "target\$outputGroup\$cohortName"
New-Item -ItemType Directory -Path $outputPath -Force | Out-Null
if ($ResumeFrom) {
    $resumePath = (Resolve-Path -LiteralPath $ResumeFrom).Path
    $resumeArtifacts = @{}
    foreach ($artifactName in @('cohort.json', 'checkpoint.json', 'transcript.json', 'approved-model-registry.json')) {
        $resumeArtifacts[$artifactName] = (Get-FileHash -LiteralPath (Join-Path $resumePath $artifactName) -Algorithm SHA256).Hash.ToLowerInvariant()
    }
    @{ parentCohort = (Split-Path -Leaf $resumePath); recordedAt = [DateTime]::UtcNow.ToString('o'); artifacts = $resumeArtifacts } |
        ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $outputPath 'resume-provenance.json') -Encoding UTF8
    $ResumeFrom = $resumePath
}
$env:AI_KNOWLEDGE_GOOGLE_LIVE = 'true'
$env:AI_KNOWLEDGE_FIXTURE_ONLY = $FixtureOnly.IsPresent.ToString().ToLowerInvariant()
$env:AI_KNOWLEDGE_CONTROL_ONLY = $ControlOnly.IsPresent.ToString().ToLowerInvariant()
$env:AI_KNOWLEDGE_BATCH = [string]$Batch
$env:AI_KNOWLEDGE_OUTPUT = $outputPath
$env:AI_KNOWLEDGE_RESUME_FROM = $ResumeFrom
$env:AI_KNOWLEDGE_CASE_IDS_FILE = $CaseIdsFile
$env:AI_KNOWLEDGE_MODEL_REGISTRY = $ModelRegistry
$env:AI_KNOWLEDGE_CASE_LIMIT = [string]$CaseLimit
$env:AI_KNOWLEDGE_SMOKE = $Smoke.IsPresent.ToString().ToLowerInvariant()
$env:AI_KNOWLEDGE_FULL_REGRESSION = $FullRegression.IsPresent.ToString().ToLowerInvariant()
Write-Output "Cohort: $outputPath"
# Compiler finishes before Surefire runs the single live test worker.
& .\mvnw.cmd -q '-Dtest=KnowledgeChatboxGoogleLiveIT' test *> (Join-Path $outputPath 'run.log')
$resultCode = $LASTEXITCODE
Write-Output "Maven exit: $resultCode; checkpoint: $outputPath"
exit $resultCode
