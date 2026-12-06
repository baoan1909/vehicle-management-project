param(
    [ValidateRange(1, 99)][int]$Batch = 5,
    [switch]$Smoke, [switch]$FullRegression, [switch]$FixtureOnly, [switch]$ControlOnly, [int]$CaseLimit = 0,
    [string]$ResumeFrom = '', [string]$CaseIdsFile = '', [string]$ModelRegistry = '',
    [string]$EvaluationPlan = '', [string]$ModelApprovalFile = '',
    [ValidateSet('REPLACE', 'FALLBACK', 'PREFER_APPROVED')][string]$ModelOverrideMode = 'REPLACE',
    [string]$CompactEvidencePath = ''
)
$ErrorActionPreference = 'Stop'
if ($ControlOnly -and ($FixtureOnly -or -not $CaseIdsFile -or $ResumeFrom -or $Batch -ne 7)) {
    throw 'ControlOnly requires Batch7, an explicit CaseIdsFile, no FixtureOnly and no resume.'
}
$backendPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\..')).Path
Set-Location -LiteralPath $backendPath

function Get-ArchiveEntrySha256($Entry) {
    $stream = $Entry.Open()
    $algorithm = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($algorithm.ComputeHash($stream)).Replace('-', '').ToLowerInvariant() }
    finally { $algorithm.Dispose(); $stream.Dispose() }
}

function Publish-CompactEvidence([string]$RawPath, [string]$Destination, [string]$Namespace) {
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $evidenceRoot = [IO.Path]::GetFullPath((Join-Path $backendPath 'docs\ai-knowledge\phase-0\authoring\evaluation\evidence'))
    $destinationPath = if ([IO.Path]::IsPathRooted($Destination)) { [IO.Path]::GetFullPath($Destination) } else { [IO.Path]::GetFullPath((Join-Path $backendPath $Destination)) }
    if (-not $destinationPath.StartsWith($evidenceRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Compact evidence must stay inside a named campaign under authoring/evaluation/evidence.'
    }
    if ($Namespace -notmatch '^[a-zA-Z0-9][a-zA-Z0-9_-]*$') { throw 'Invalid evidence namespace' }
    $RawPath = (Resolve-Path -LiteralPath $RawPath).Path.TrimEnd([char[]]'\/')
    $targetRoot = [IO.Path]::GetFullPath((Join-Path $backendPath 'target'))
    if (-not $RawPath.StartsWith($targetRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Raw evidence must be under target' }
    New-Item -ItemType Directory -Path $destinationPath -Force | Out-Null
    $checkedDirectory = Get-Item -LiteralPath $destinationPath
    while ($checkedDirectory -and $checkedDirectory.FullName.Length -ge $backendPath.Length) {
        if ($checkedDirectory.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Reparse evidence destination' }
        $checkedDirectory = $checkedDirectory.Parent
    }
    $finalArchive = Join-Path $destinationPath 'evidence.zip'
    $temporaryArchive = Join-Path $backendPath ('target\evidence-package-' + [Guid]::NewGuid().ToString('N') + '.zip')
    $expected = @{}
    try {
        if (Test-Path -LiteralPath $finalArchive) {
            $previous = [IO.Compression.ZipFile]::OpenRead($finalArchive)
            try { foreach ($entry in $previous.Entries) { if ($entry.Name) { $expected[$entry.FullName] = Get-ArchiveEntrySha256 $entry } } }
            finally { $previous.Dispose() }
            Copy-Item -LiteralPath $finalArchive -Destination $temporaryArchive
        }
        $rawFiles = @(Get-ChildItem -LiteralPath $RawPath -File -Recurse | Sort-Object FullName)
        if ((Get-Item -LiteralPath $RawPath).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Reparse raw evidence root' }
        if (Get-ChildItem -LiteralPath $RawPath -Recurse -Force | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }) { throw 'Reparse raw evidence' }
        $keys = @([Environment]::GetEnvironmentVariables('Process').GetEnumerator() | Where-Object { $_.Key -match '^GEMINI_API_KEY(?:_\d+)?$' -and $_.Value } | ForEach-Object { [string]$_.Value })
        $archive = [IO.Compression.ZipFile]::Open($temporaryArchive, [IO.Compression.ZipArchiveMode]::Update)
        try {
            foreach ($file in $rawFiles) {
                $text = [IO.File]::ReadAllText($file.FullName)
                foreach ($key in $keys) { if ($text.Contains($key)) { throw 'Configured key detected in evidence; archive was not published.' } }
                $relative = $file.FullName.Substring($RawPath.Length).TrimStart([char[]]'\/').Replace('\', '/')
                $entryName = $Namespace + '/' + $relative
                if ($archive.GetEntry($entryName)) { throw 'Refusing to overwrite archived evidence namespace' }
                [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $entryName, [IO.Compression.CompressionLevel]::Optimal) | Out-Null
                $expected[$entryName] = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
            }
        } finally { $archive.Dispose() }
        $verification = [IO.Compression.ZipFile]::OpenRead($temporaryArchive)
        try {
            foreach ($name in $expected.Keys) {
                $entry = $verification.GetEntry($name)
                if (-not $entry -or (Get-ArchiveEntrySha256 $entry) -ne $expected[$name]) { throw 'Lossless archive verification failed' }
            }
        } finally { $verification.Dispose() }
        Move-Item -LiteralPath $temporaryArchive -Destination $finalArchive -Force
        Write-Output "Compact evidence verified: $finalArchive; namespace: $Namespace; raw files: $($rawFiles.Count)"
    } finally { if (Test-Path -LiteralPath $temporaryArchive) { Remove-Item -LiteralPath $temporaryArchive -Force } }
}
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
    $transcriptArtifact = if (Test-Path -LiteralPath (Join-Path $resumePath 'transcript.jsonl')) { 'transcript.jsonl' } else { 'transcript.json' }
    foreach ($artifactName in @('cohort.json', 'checkpoint.json', $transcriptArtifact, 'approved-model-registry.json')) {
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
if ($EvaluationPlan) {
    $planPath = (Resolve-Path -LiteralPath $EvaluationPlan).Path
    $plan = Get-Content -LiteralPath $planPath -Raw -Encoding UTF8 | ConvertFrom-Json
    $env:AI_KNOWLEDGE_EVALUATION_PLAN = $planPath
    if (-not $FixtureOnly -and $plan.status -ne 'FROZEN') { throw 'Live execution requires a frozen evaluation plan.' }
    $inputs = Join-Path $outputPath 'inputs'
    New-Item -ItemType Directory -Path $inputs | Out-Null
    Copy-Item -LiteralPath $planPath -Destination (Join-Path $inputs 'evaluation-plan.json')
    $planDirectory = Split-Path -Parent $planPath
    $inputNames = @($plan.casesFile) + @($plan.oracleFilesSha256.PSObject.Properties.Name)
    foreach ($inputName in $inputNames) {
        if (-not $inputName -or [IO.Path]::GetFileName($inputName) -ne $inputName) { throw 'Plan input must be a basename' }
        Copy-Item -LiteralPath (Join-Path $planDirectory $inputName) -Destination (Join-Path $inputs $inputName)
    }
    if ($plan.effectiveRuntimePolicy) {
        $env:AI_KNOWLEDGE_TEST_MAX_OUTPUT_TOKENS = [string]$plan.effectiveRuntimePolicy.maxOutputTokens
        $env:AI_KNOWLEDGE_TEST_REQUEST_TIMEOUT_SECONDS = [string][int]([Xml.XmlConvert]::ToTimeSpan($plan.effectiveRuntimePolicy.effectiveRequestTimeout).TotalSeconds)
        $env:AI_KNOWLEDGE_TEST_UPSTREAM_TIMEOUT_SECONDS = [string]$plan.effectiveRuntimePolicy.upstreamTimeoutSeconds
        $env:AI_KNOWLEDGE_REQUIRE_ALL_MODELS_503_BEFORE_KEY_SWITCH = [string]$plan.effectiveRuntimePolicy.strictAllModels503BeforeKeySwitch
        $env:AI_KNOWLEDGE_ALLOW_VERIFIED_DAILY_QUOTA_KEY_SWITCH = [string]$plan.effectiveRuntimePolicy.allowVerifiedDailyQuotaKeySwitch
        $env:AI_KNOWLEDGE_FAST_CACHED_EMBEDDINGS = [string]$plan.effectiveRuntimePolicy.fastCachedEmbeddings
        $env:AI_KNOWLEDGE_MAX_GENERATION_FAILURES = [string]$plan.effectiveRuntimePolicy.maxGenerationFailures
        foreach ($name in @('AI_KNOWLEDGE_REQUIRE_ALL_MODELS_503_BEFORE_KEY_SWITCH', 'AI_KNOWLEDGE_ALLOW_VERIFIED_DAILY_QUOTA_KEY_SWITCH', 'AI_KNOWLEDGE_FAST_CACHED_EMBEDDINGS')) {
            [Environment]::SetEnvironmentVariable($name, [Environment]::GetEnvironmentVariable($name).ToLowerInvariant(), 'Process')
        }
    }
}
if ($ModelApprovalFile) {
    $env:AI_KNOWLEDGE_TEST_MODEL_APPROVAL_FILE = (Resolve-Path -LiteralPath $ModelApprovalFile).Path
    $env:AI_KNOWLEDGE_TEST_MODEL_OVERRIDE_MODE = $ModelOverrideMode
    if ($EvaluationPlan) { Copy-Item -LiteralPath $env:AI_KNOWLEDGE_TEST_MODEL_APPROVAL_FILE -Destination (Join-Path $inputs 'model-approval.json') }
}
Write-Output "Cohort: $outputPath"
# Compiler finishes before Surefire runs the single live test worker.
& .\mvnw.cmd -q '-Dtest=KnowledgeChatboxGoogleLiveIT' test *> (Join-Path $outputPath 'run.log')
$resultCode = $LASTEXITCODE
if ($CompactEvidencePath) { Publish-CompactEvidence $outputPath $CompactEvidencePath $cohortName }
Write-Output "Maven exit: $resultCode; checkpoint: $outputPath"
exit $resultCode
