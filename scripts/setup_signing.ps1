# TFT Scryer 서명 키를 만들고 GitHub에 등록합니다. Windows PowerShell에서 실행합니다.
#
# - 키와 비밀번호는 이 PC에서 만들어져 이 PC와 GitHub 시크릿에만 들어갑니다. 화면에는 찍지 않습니다.
# - 이미 만든 키나 등록된 키는 덮어쓰지 않습니다. 중간에 멈추면 다시 실행하면 이어집니다.
# - 프로그램 설치와 GitHub 로그인은 직접 확인하고 진행합니다.

$TftRepo    = 'ChosunEngineering/tft-overlay'
$TftSecrets = 'KEYSTORE_BASE64', 'KEYSTORE_PASSWORD', 'KEY_ALIAS', 'KEY_PASSWORD'

function Install-TftTool([string]$Command, [string]$WingetId, [string]$Label) {
    if (Get-Command $Command -ErrorAction SilentlyContinue) { return }
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        throw "winget이 없습니다. Microsoft Store에서 '앱 설치 관리자'를 업데이트한 뒤 다시 실행해 주세요."
    }
    Write-Host "$Label 설치를 시작합니다. 물어보면 확인하고 진행해 주세요."
    winget install --id $WingetId --exact --source winget | Out-Host
    # 방금 설치한 프로그램을 이 창에서 바로 찾도록 경로를 다시 읽습니다.
    $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' +
                [Environment]::GetEnvironmentVariable('Path', 'User')
    if (-not (Get-Command $Command -ErrorAction SilentlyContinue)) {
        throw "$Label 설치를 확인하지 못했습니다. PowerShell을 닫았다가 다시 열고 실행해 주세요."
    }
}

# 키와 비밀번호 파일의 위치를 돌려줍니다. 이미 있으면 새로 만들지 않습니다.
function New-TftSigningKey([string]$Dir) {
    $key  = Join-Path $Dir 'tftscryer-release.keystore'
    $pass = Join-Path $Dir 'password.txt'
    New-Item -ItemType Directory -Force -Path $Dir | Out-Null

    if ((Test-Path $key) -and -not (Test-Path $pass)) {
        throw "키는 있는데 비밀번호 파일이 없습니다. $Dir 폴더를 그대로 두고 알려 주세요."
    }
    $isNew = -not (Test-Path $key)
    if ($isNew) {
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        $rng.GetBytes($bytes); $rng.Dispose()
        [IO.File]::WriteAllText($pass, [BitConverter]::ToString($bytes).Replace('-', '').ToLower())
    }

    # 비밀번호는 명령줄 대신 환경 변수로만 넘깁니다.
    $env:TFT_KEY_PASS = [IO.File]::ReadAllText($pass).Trim()
    try {
        if ($isNew) {
            $tmp = "$key.tmp"
            if (Test-Path $tmp) { Remove-Item $tmp }
            keytool -genkeypair -keystore $tmp -storetype PKCS12 -alias tftscryer `
                -keyalg RSA -keysize 2048 -validity 10000 `
                -dname 'CN=TFT Scryer Korean fork, O=ChosunEngineering, C=KR' `
                -storepass:env TFT_KEY_PASS -keypass:env TFT_KEY_PASS | Out-Host
            if ($LASTEXITCODE -ne 0) { throw '키를 만들지 못했습니다.' }
            Move-Item $tmp $key
        }
        keytool -list -keystore $key -alias tftscryer -storepass:env TFT_KEY_PASS | Out-Null
        if ($LASTEXITCODE -ne 0) { throw '키와 비밀번호가 서로 맞지 않습니다.' }
    } finally {
        Remove-Item Env:TFT_KEY_PASS -ErrorAction SilentlyContinue
    }
    return @{ Key = $key; Pass = $pass }
}

function Get-TftSecretNames {
    $names = @(gh api "repos/$TftRepo/actions/secrets" --jq '.secrets[].name')
    if ($LASTEXITCODE -ne 0) { throw 'GitHub에 등록된 값을 확인하지 못했습니다.' }
    return $names
}

function Set-TftSecret([string]$Name, [string]$Value) {
    # 콘솔이 UTF-8이면 Windows PowerShell이 값 앞에 안 보이는 글자(BOM)를 붙여 키가 깨집니다.
    # 보내는 동안만 ASCII로 바꿉니다.
    $OutputEncoding = [Text.Encoding]::ASCII
    $before = [Console]::InputEncoding
    try {
        [Console]::InputEncoding = [Text.Encoding]::ASCII
        $Value | gh secret set $Name --repo $TftRepo | Out-Host
        $code = $LASTEXITCODE
    } finally {
        [Console]::InputEncoding = $before
    }
    if ($code -ne 0) { throw "$Name 등록에 실패했습니다." }
}

function Register-TftSigningKey([string]$Dir) {
    Install-TftTool 'keytool' 'EclipseAdoptium.Temurin.17.JDK' 'Java'
    Install-TftTool 'gh' 'GitHub.cli' 'GitHub 도구'

    gh auth token --hostname github.com | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host 'GitHub에 로그인합니다. 화면의 코드를 브라우저에 입력해 주세요.'
        gh auth login --hostname github.com --git-protocol https --web
        if ($LASTEXITCODE -ne 0) { throw 'GitHub 로그인이 끝나지 않았습니다.' }
    }
    $admin = gh api "repos/$TftRepo" --jq '.permissions.admin'
    if ($LASTEXITCODE -ne 0 -or "$admin" -ne 'true') {
        throw "지금 로그인한 계정은 $TftRepo 저장소 주인이 아닙니다. 'gh auth logout' 뒤에 다시 실행해 주세요."
    }

    $names = @(Get-TftSecretNames)
    if ($names -contains 'SIGNING_KEY') {
        Write-Host '휴대폰에서 만든 키가 이미 등록돼 있습니다. 아무것도 바꾸지 않았습니다.' -ForegroundColor Green
        return
    }
    if (@($TftSecrets | Where-Object { $names -notcontains $_ }).Count -eq 0) {
        Write-Host '네 개가 이미 모두 등록돼 있습니다. 아무것도 바꾸지 않았습니다.' -ForegroundColor Green
        return
    }
    if (($names -contains 'KEYSTORE_BASE64') -and -not (Test-Path (Join-Path $Dir 'tftscryer-release.keystore'))) {
        throw 'GitHub에는 키가 있는데 이 PC에는 없습니다. 처음 키를 만든 PC에서 실행하거나 알려 주세요.'
    }

    $files = New-TftSigningKey $Dir
    $password = [IO.File]::ReadAllText($files.Pass).Trim()
    Set-TftSecret 'KEYSTORE_BASE64'   ([Convert]::ToBase64String([IO.File]::ReadAllBytes($files.Key)))
    Set-TftSecret 'KEYSTORE_PASSWORD' $password
    Set-TftSecret 'KEY_ALIAS'         'tftscryer'
    Set-TftSecret 'KEY_PASSWORD'      $password

    $names = @(Get-TftSecretNames)
    if (@($TftSecrets | Where-Object { $names -notcontains $_ }).Count -ne 0) {
        throw '일부가 등록되지 않았습니다. 다시 실행해 주세요.'
    }
    Write-Host ''
    Write-Host '등록이 끝났습니다.' -ForegroundColor Green
    Write-Host "마지막으로 이 폴더를 USB 등에 통째로 복사해 두세요: $Dir"
    Write-Host '폴더를 잃어버리면 이미 깔린 앱을 덮어 설치할 수 없습니다. 남에게 보내지 마세요.'
}

if (-not $env:TFT_KEY_TEST) {
    try { Register-TftSigningKey (Join-Path $HOME 'tft-key') }
    catch { Write-Host "멈췄습니다: $($_.Exception.Message)" -ForegroundColor Red }
}
