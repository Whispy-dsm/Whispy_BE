param(
  [Parameter(Mandatory = $true)]
  [string] $CommitMessageFile
)

$ErrorActionPreference = 'Stop'
$HookName = 'commit-msg'

function Fail([string] $Message) {
  [Console]::Error.WriteLine("[$HookName] ERROR: $Message")
  exit 1
}

function Test-ContainsHangul([string] $Value) {
  foreach ($character in $Value.ToCharArray()) {
    $codePoint = [int][char]$character
    if (
      ($codePoint -ge 0xAC00 -and $codePoint -le 0xD7A3) -or
      ($codePoint -ge 0x3130 -and $codePoint -le 0x318F)
    ) {
      return $true
    }
  }

  return $false
}

if (-not (Test-Path -LiteralPath $CommitMessageFile)) {
  Fail "Commit message file was not found: $CommitMessageFile"
}

$message = Get-Content -LiteralPath $CommitMessageFile -Raw -Encoding UTF8
$firstLine = (($message -split "(`r`n|`n|`r)") | Where-Object { $_ -ne $null } | Select-Object -First 1).Trim()

if ([string]::IsNullOrWhiteSpace($firstLine)) {
  Fail 'Commit message must not be empty.'
}

if ($firstLine -like 'Merge *') {
  Write-Host "[$HookName] merge commit message accepted"
  exit 0
}

$pattern = '^(feat|fix|refactor|chore|docs|test|perf|style|build|ci|revert|rename|remove)( \( #[0-9]+ \))? : .+$'
if ($firstLine -notmatch $pattern) {
  Fail 'Commit message must match "<type> : <Korean description>" or "<type> ( #issue ) : <Korean description>".'
}

$description = ($firstLine -replace '^(feat|fix|refactor|chore|docs|test|perf|style|build|ci|revert|rename|remove)( \( #[0-9]+ \))? : ', '').Trim()
if (-not (Test-ContainsHangul $description)) {
  Fail 'Commit message description must contain Korean text.'
}

Write-Host "[$HookName] commit message accepted"
