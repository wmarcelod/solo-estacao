# Gera a chave de upload (só na primeira vez) e o AAB assinado do Solo Estação.
# Uso: dois cliques em scripts\gerar-aab.cmd, ou: powershell -ExecutionPolicy Bypass -File scripts\gerar-aab.ps1
# A chave fica fora do repositório, em %USERPROFILE%\solo-estacao-upload\upload.jks.
# As senhas só existem nesta janela: não são gravadas em arquivo nem no Git.

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

function Parar($msg) { Write-Host ""; Write-Host "ERRO: $msg" -ForegroundColor Red; exit 1 }
function Passo($msg) { Write-Host ""; Write-Host "== $msg" -ForegroundColor Cyan }

# 1. Java (JDK 17 ou mais novo). Usa o JAVA_HOME ou o JDK que vem com o Android Studio.
Passo "Procurando o Java"
$javaHome = $env:JAVA_HOME
if (-not $javaHome -or -not (Test-Path "$javaHome\bin\keytool.exe")) {
    $candidatos = @(
        "$env:ProgramFiles\Android\Android Studio\jbr",
        "$env:LOCALAPPDATA\Programs\Android Studio\jbr",
        "$env:ProgramFiles\Android\Android Studio\jre"
    )
    $javaHome = $candidatos | Where-Object { Test-Path "$_\bin\keytool.exe" } | Select-Object -First 1
}
if (-not $javaHome) { Parar "não achei o Java. Instale o Android Studio (ele traz o JDK) ou defina JAVA_HOME." }
$env:JAVA_HOME = $javaHome
$keytool = "$javaHome\bin\keytool.exe"
$jarsigner = "$javaHome\bin\jarsigner.exe"
Write-Host "Java: $javaHome"

# 2. Android SDK. Grava local.properties se faltar e instala a plataforma 37 e o build-tools 36.
Passo "Procurando o Android SDK"
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = "$env:LOCALAPPDATA\Android\Sdk" }
if (-not (Test-Path $sdk)) { Parar "não achei o Android SDK em $sdk. Abra o Android Studio uma vez para ele instalar o SDK." }
Write-Host "SDK: $sdk"
if (-not (Test-Path "$repo\local.properties")) {
    "sdk.dir=$($sdk -replace '\\','\\')" | Set-Content -Encoding ASCII "$repo\local.properties"
}
$sdkmanager = Get-ChildItem "$sdk\cmdline-tools" -Recurse -Filter sdkmanager.bat -ErrorAction SilentlyContinue | Select-Object -First 1
if ($sdkmanager) {
    if (-not (Test-Path "$sdk\platforms\android-37.0") -or -not (Test-Path "$sdk\build-tools\36.0.0")) {
        Write-Host "Instalando plataforma 37 e build-tools 36 (aceite as licenças se pedir)"
        & $sdkmanager.FullName "platforms;android-37.0" "build-tools;36.0.0"
    }
} else {
    Write-Host "Sem sdkmanager; o Gradle tenta baixar o que faltar." -ForegroundColor Yellow
}

# 3. Chave de upload: cria só se ainda não existir.
$pasta = "$env:USERPROFILE\solo-estacao-upload"
$jks = "$pasta\upload.jks"
if (-not (Test-Path $jks)) {
    Passo "Criando a chave de upload (primeira vez)"
    New-Item -ItemType Directory -Force $pasta | Out-Null
    $nome = Read-Host "Nome no certificado [Marcelo Duchene]"
    if (-not $nome) { $nome = "Marcelo Duchene" }
    Write-Host "O keytool vai pedir uma senha. Use uma senha forte e guarde no seu gerenciador de senhas."
    & $keytool -genkeypair -v -storetype PKCS12 -keystore $jks -alias upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=$nome, O=Solo Estacao, C=BR"
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $jks)) { Parar "o keytool não criou a chave." }
    Write-Host ""
    Write-Host "Chave criada em $jks" -ForegroundColor Green
    Write-Host "FAÇA BACKUP desse arquivo e da senha. Sem eles você não envia atualizações sem pedir troca de chave ao Google." -ForegroundColor Yellow
} else {
    Passo "Usando a chave que já existe em $jks"
}

# 4. Senha só para esta execução.
$seg = Read-Host "Senha da chave de upload" -AsSecureString
$senha = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seg))
& $keytool -list -keystore $jks -storepass $senha -alias upload *> $null
if ($LASTEXITCODE -ne 0) { Parar "senha errada ou alias 'upload' não encontrado." }

$env:SOLO_UPLOAD_STORE_FILE = $jks
$env:SOLO_UPLOAD_STORE_PASSWORD = $senha
$env:SOLO_UPLOAD_KEY_ALIAS = 'upload'
$env:SOLO_UPLOAD_KEY_PASSWORD = $senha

# 5. Compilar.
Passo "Gerando o AAB (a primeira vez demora, o Gradle baixa dependências)"
try {
    & "$repo\gradlew.bat" --no-daemon clean bundleRelease
    $ok = ($LASTEXITCODE -eq 0)
} finally {
    Remove-Item Env:SOLO_UPLOAD_STORE_PASSWORD, Env:SOLO_UPLOAD_KEY_PASSWORD -ErrorAction SilentlyContinue
    $senha = $null
}
if (-not $ok) { Parar "o Gradle falhou. Veja as mensagens acima." }

# 6. Conferir a assinatura.
$aab = "$repo\app\build\outputs\bundle\release\app-release.aab"
if (-not (Test-Path $aab)) { Parar "não achei $aab." }
Passo "Conferindo a assinatura"
$verif = & $jarsigner -verify $aab 2>&1 | Out-String
if ($verif -notmatch 'jar verified') { Write-Host $verif; Parar "o AAB não saiu assinado." }

$destino = "$pasta\solo-estacao-0.4.0.aab"
Copy-Item $aab $destino -Force
Write-Host ""
Write-Host "Pronto: $destino" -ForegroundColor Green
Write-Host "Envie esse arquivo no Play Console (Teste interno ou Teste fechado > Criar versão)."
Start-Process explorer.exe "/select,`"$destino`""
