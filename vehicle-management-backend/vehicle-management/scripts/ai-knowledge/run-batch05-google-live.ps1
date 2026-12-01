param([switch]$Smoke, [switch]$FullRegression, [int]$CaseLimit = 0, [string]$ResumeFrom = '', [string]$CaseIdsFile = '', [string]$ModelRegistry = '')
# Compatibility entry point; the shared runner owns all live behavior.
& (Join-Path $PSScriptRoot 'run-google-live.ps1') -Batch 5 -Smoke:$Smoke -FullRegression:$FullRegression -CaseLimit $CaseLimit -ResumeFrom $ResumeFrom -CaseIdsFile $CaseIdsFile -ModelRegistry $ModelRegistry
exit $LASTEXITCODE
