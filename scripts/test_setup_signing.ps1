# Runs setup_signing.ps1 end to end against a fake `gh`. Nothing reaches GitHub.
$ErrorActionPreference = 'Stop'
$env:TFT_KEY_TEST = '1'
# load it the way `irm ... | iex` does
Invoke-Expression ([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'setup_signing.ps1'), [Text.Encoding]::UTF8))

function Check([bool]$Ok, [string]$What) { if (-not $Ok) { throw "FAILED: $What" }; Write-Host "ok: $What" }

$global:Store = @{}
$global:Sets = 0
function gh {
    $piped = @($input) -join "`n"
    $global:LASTEXITCODE = 0
    $line = $args -join ' '
    if ($line -like 'auth token*') { 'fake' }
    elseif ($line -like '*permissions.admin*') { 'true' }
    elseif ($line -like '*actions/secrets*') { $global:Store.Keys }
    elseif ($line -like 'secret set*') { $global:Store[$args[2]] = $piped; $global:Sets++ }
    else { throw "unexpected gh call: $line" }
}

$dir = Join-Path ([IO.Path]::GetTempPath()) ("tft key " + [Guid]::NewGuid())
$out = Register-TftSigningKey $dir 6>&1 | Out-String
$keyFile = Join-Path $dir 'tftscryer-release.keystore'
$pw = [IO.File]::ReadAllText((Join-Path $dir 'password.txt'))
$hash = (Get-FileHash $keyFile).Hash

Check ($pw.Length -eq 64) 'long random password'
Check (-not $out.Contains($pw)) 'password is not printed'
Check ($global:Store.Count -eq 4) 'four secrets registered'
Check ($global:Store['KEYSTORE_BASE64'] -eq [Convert]::ToBase64String([IO.File]::ReadAllBytes($keyFile))) 'key matches the file'
Check (($global:Store['KEYSTORE_PASSWORD'] -eq $pw) -and ($global:Store['KEY_PASSWORD'] -eq $pw)) 'passwords match the file'
Check ($global:Store['KEY_ALIAS'] -eq 'tftscryer') 'alias'
Check (-not (Test-Path Env:TFT_KEY_PASS)) 'password left the environment'

Register-TftSigningKey $dir
Check ($global:Sets -eq 4) 'second run changes nothing'

$global:Store.Remove('KEY_PASSWORD')
Register-TftSigningKey $dir
Check (((Get-FileHash $keyFile).Hash -eq $hash) -and ($global:Store['KEY_PASSWORD'] -eq $pw)) 'an interrupted run resumes with the same key'

$global:Store.Remove('KEY_PASSWORD')
$stopped = $false
try { Register-TftSigningKey "$dir-other" } catch { $stopped = $true }
Check ($stopped -and -not (Test-Path "$dir-other")) 'a key registered from another PC is never replaced'

# a real program must receive exactly the value plus a line break, which gh strips
$OutputEncoding = [Text.Encoding]::ASCII
$got = 'abc123' | python -c "import sys; print(sys.stdin.buffer.read().rstrip(b'\r\n') == b'abc123')"
Check ("$got".Trim() -eq 'True') 'piped value arrives unchanged'

Remove-Item -Recurse -Force $dir
