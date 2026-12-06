#Requires -RunAsAdministrator
[CmdletBinding()]
param(
    [string]$KmsHost = "__KMS_HOST__",
    [int]$KmsPort = __KMS_PORT__,
    [Security.SecureString]$ActivationApiKey
)

$ErrorActionPreference = "Stop"

function ConvertTo-Base64Url {
    param([byte[]]$Bytes)
    return [Convert]::ToBase64String($Bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

function Request-KmsAccess {
    if (-not $ActivationApiKey) {
        $script:ActivationApiKey = Read-Host "Clave API de Requiem" -AsSecureString
    }
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($ActivationApiKey)
    try {
        $plainApiKey = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
        if ($plainApiKey -notmatch '^rq_([a-f0-9]{24})_(.+)$') {
            throw "La clave API no tiene un formato válido."
        }
        $tokenId = $Matches[1]
        $sha = [Security.Cryptography.SHA256]::Create()
        $key = $sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($plainApiKey))
        $challenge = Invoke-RestMethod -Method Get -Uri "http://${KmsHost}:${KmsPort}/api/v1/kms-access/challenge"
        $hmac = [Security.Cryptography.HMACSHA256]::new($key)
        $proof = ConvertTo-Base64Url $hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes([string]$challenge.nonce))
        $body = @{ tokenId = $tokenId; nonce = [string]$challenge.nonce; proof = $proof } | ConvertTo-Json -Compress
        Invoke-RestMethod -Method Post -ContentType "application/json" -Body $body -Uri "http://${KmsHost}:${KmsPort}/api/v1/kms-access/authorize" | Out-Null
        Write-Host "Acceso KMS autorizado temporalmente para esta IP."
    } finally {
        if ($plainApiKey) { $plainApiKey = $null }
        if ($bstr -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
    }
}

function Invoke-CScript {
    param([string]$Script, [string[]]$Arguments)
    & "$env:SystemRoot\System32\cscript.exe" //Nologo $Script @Arguments
    if ($LASTEXITCODE -ne 0) { throw "cscript termino con codigo $LASTEXITCODE" }
}

Request-KmsAccess

# Official Microsoft GVLKs, indexed by Windows' EditionID registry value.
$windowsGvlks = @{
    Professional = "W269N-WFGWX-YVC9B-4J6C9-T83GX"
    ProfessionalN = "MH37W-N47XK-V7XM9-C7227-GCQG9"
    ProfessionalWorkstation = "NRG8B-VKK3Q-CXVCJ-9G2XF-6Q84J"
    ProfessionalWorkstationN = "9FNHH-K3HBT-3W4TD-6383H-6XYWF"
    ProfessionalEducation = "6TP4R-GNPTD-KYYHQ-7B7DP-J447Y"
    ProfessionalEducationN = "YVWGF-BXNMC-HTQYQ-CPQ99-66QFC"
    Education = "NW6C2-QMPVW-D7KKK-3GKT6-VCFB2"
    EducationN = "2WH4N-8QGBV-H22JP-CT43Q-MDWWJ"
    Enterprise = "NPPR9-FWDCX-D2C8J-H872K-2YT43"
    EnterpriseN = "DPH2V-TTNVB-4X9Q3-TJR4H-KHJW4"
    EnterpriseG = "YYVX9-NTFWV-6MDM3-9PT4T-4M68B"
    EnterpriseGN = "44RPN-FTY23-9VTTB-MP9BX-T84FV"
    EnterpriseS = "M7XTQ-FN8P6-TTKYV-9D4CC-J462D"
    EnterpriseSN = "92NFX-8DJQP-P6BBQ-THF9C-7CG2H"
    IoTEnterpriseS = "KBN8V-HFGQ4-MGXVD-347P6-PDQGT"
}

# Editions shared by multiple Windows releases need build-specific keys.
$keysByBuildAndEdition = @{
    "26100:ServerStandard" = "TVRH6-WHNXV-R9WG3-9XRFY-MY832"
    "26100:ServerDatacenter" = "D764K-2NDRG-47T6Q-P8T8W-YP6DF"
    "26100:ServerAzureCor" = "XGN3F-F394H-FD2MY-PP6FD-8MCRC"
    "20348:ServerStandard" = "VDYBN-27WPP-V4HQT-9VMD4-VMK7H"
    "20348:ServerDatacenter" = "WX4NM-KYWYW-QJJR4-XV3QB-6VM33"
    "17763:ServerStandard" = "N69G4-B89J2-4G8F4-WWYCC-J464C"
    "17763:ServerDatacenter" = "WMDGN-G9PQG-XVVXX-R3X43-63DFG"
    "14393:ServerStandard" = "WC2BQ-8NRM3-FDDYY-2BFGV-KHKQY"
    "14393:ServerDatacenter" = "CB7KF-BWN84-R7R2Y-793K2-8XDDG"
    "14393:EnterpriseS" = "DCPHK-NFMTC-H88MJ-PFHPY-QJ4BJ"
    "14393:EnterpriseSN" = "QFFDN-GRT3P-VKWWX-X7T3R-8B639"
    "9600:Professional" = "GCRJD-8NW9H-F2CDX-CCM8D-9D6T9"
    "9600:ProfessionalN" = "HMCNV-VVBFX-7HMBH-CTY9B-B4FXY"
    "9600:Enterprise" = "MHF9N-XY6XB-WVXMC-BTDCT-MKKG7"
    "9600:EnterpriseN" = "TT4HM-HN7YT-62K67-RGRQJ-JFFXW"
    "9600:ServerStandard" = "D2N9P-3P6X9-2R39C-7RTCD-MDVJX"
    "9600:ServerDatacenter" = "W3GGN-FT8W3-Y4M27-J84CP-Q3VJ9"
    "9200:Professional" = "NG4HW-VH26C-733KW-K6F98-J8CK4"
    "9200:ProfessionalN" = "XCVCF-2NXM9-723PB-MHCB7-2RYQQ"
    "9200:Enterprise" = "32JNW-9KQ84-P47T8-D8GGY-CWCK7"
    "9200:EnterpriseN" = "JMNMF-RHW7P-DMY6X-RF3DR-X2BQT"
    "9200:ServerStandard" = "XC9B7-NBPP2-83J2H-RHMBY-92BT4"
    "9200:ServerDatacenter" = "48HP8-DN98B-MYWDG-T2DCC-8W83P"
    "7601:Professional" = "FJ82H-XT6CR-J8D7P-XQJJ2-GPDD4"
    "7601:ProfessionalN" = "MRPKT-YTG23-K7D7T-X2JMM-QY7MG"
    "7601:Enterprise" = "33PXH-7Y6KF-2VJC9-XBBR8-HVTHH"
    "7601:EnterpriseN" = "YDRBP-3D83W-TY26F-D46B2-XCKRJ"
    "7601:ServerStandard" = "YC6KT-GKW9T-YTKYR-T4X34-R7VHC"
    "7601:ServerEnterprise" = "489J6-VHDMP-X63PK-3K798-CPX3Y"
    "7601:ServerDatacenter" = "74YFP-3QFB3-KQT8W-PMXWJ-7M648"
}

$currentVersion = Get-ItemProperty "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion"
$editionId = [string]$currentVersion.EditionID
$productName = [string]$currentVersion.ProductName
$build = [string]$currentVersion.CurrentBuildNumber
$windowsKey = $windowsGvlks[$editionId]
$versionedKey = $keysByBuildAndEdition["${build}:${editionId}"]
if ($versionedKey) { $windowsKey = $versionedKey }

# Never use a modern client GVLK as a fallback on Windows 8.1 or earlier.
if ([int]$build -lt 10240 -and -not $versionedKey) { $windowsKey = $null }

Write-Host "Windows detectado: $productName ($editionId, build $build)"
if ($editionId -match "^(Core|Home)") {
    Write-Warning "Windows Home/Core no es una edicion de licencia por volumen y no admite KMS. No se modifico su licencia."
} elseif ($editionId -like "*Eval") {
    Write-Warning "Una edicion Evaluation debe convertirse legalmente a una edicion completa antes de usar KMS."
} elseif ($windowsKey) {
    $slmgr = "$env:SystemRoot\System32\slmgr.vbs"
    Invoke-CScript $slmgr @("/ipk", $windowsKey)
    Invoke-CScript $slmgr @("/skms", "${KmsHost}:${KmsPort}")
    Invoke-CScript $slmgr @("/ato")
} else {
    Write-Warning "No hay una GVLK configurada para EditionID '$editionId'; Windows no fue modificado."
}

# Volume Office already includes its matching GVLK. Configure each discovered
# OSPP installation once; never guess a suite, Project, or Visio key.
$officeCandidates = @(
    "$env:ProgramFiles\Microsoft Office\Office16\OSPP.VBS",
    "${env:ProgramFiles(x86)}\Microsoft Office\Office16\OSPP.VBS",
    "$env:ProgramFiles\Microsoft Office\root\Office16\OSPP.VBS",
    "${env:ProgramFiles(x86)}\Microsoft Office\root\Office16\OSPP.VBS",
    "$env:ProgramFiles\Microsoft Office\Office15\OSPP.VBS",
    "${env:ProgramFiles(x86)}\Microsoft Office\Office15\OSPP.VBS"
) | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -Unique

if (@($officeCandidates).Count -eq 0) {
    Write-Host "No se encontro una instalacion de Office compatible con OSPP."
} else {
    foreach ($ospp in $officeCandidates) {
        Write-Host "Configurando Office mediante $ospp"
        Invoke-CScript $ospp @("/sethst:$KmsHost")
        Invoke-CScript $ospp @("/setprt:$KmsPort")
        Invoke-CScript $ospp @("/act")
    }
}

Write-Host "Proceso terminado. Solo se intentaron productos validos para activacion por volumen KMS."
