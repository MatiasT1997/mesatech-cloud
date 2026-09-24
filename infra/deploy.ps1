# =============================================================================
# MesaTech Cloud - Compila los 3 backends y los sube a la EC2 (Windows PowerShell)
#
# Uso:
#   .\infra\deploy.ps1 -Ec2Host 3.85.10.20 -KeyFile C:\ruta\labsuser.pem
#   .\infra\deploy.ps1 -Ec2Host 3.85.10.20 -KeyFile C:\ruta\labsuser.pem -Setup   (primera vez)
# Requisitos: JDK 17, Maven (mvn) y OpenSSH (scp/ssh vienen con Windows 10/11)
# =============================================================================
param(
    [Parameter(Mandatory = $true)][string]$Ec2Host,
    [Parameter(Mandatory = $true)][string]$KeyFile,
    [string]$User = "ec2-user",
    [switch]$Setup,
    [switch]$SkipBuild
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$destino = "$User@$Ec2Host"
$ssh = @("-i", $KeyFile, "-o", "StrictHostKeyChecking=accept-new")

if (-not $SkipBuild) {
    foreach ($m in "ms-catalogo", "ms-solicitudes", "bff") {
        Write-Host "==> Compilando $m" -ForegroundColor Cyan
        Push-Location (Join-Path $root $m)
        mvn -q -B clean package
        if ($LASTEXITCODE -ne 0) { Pop-Location; throw "Fallo la compilacion de $m" }
        Pop-Location
    }
}

Write-Host "==> Subiendo scripts de infraestructura" -ForegroundColor Cyan
scp @ssh -r (Join-Path $root "infra\ec2") "${destino}:~/"

Write-Host "==> Subiendo .jar" -ForegroundColor Cyan
scp @ssh `
    (Join-Path $root "bff\target\bff.jar") `
    (Join-Path $root "ms-solicitudes\target\ms-solicitudes.jar") `
    (Join-Path $root "ms-catalogo\target\ms-catalogo.jar") `
    "${destino}:~/"

if ($Setup) {
    Write-Host ""
    Write-Host "Primera vez: conectese y ejecute setup-ec2.sh con sus variables:" -ForegroundColor Yellow
    Write-Host "  ssh -i $KeyFile $destino"
    Write-Host "  export DB_PASS_SOLICITUDES='...' DB_PASS_CATALOGO='...'"
    Write-Host "  export ENTRA_TENANT_ID='...' ENTRA_API_AUDIENCE='...'"
    Write-Host "  sudo -E bash ~/ec2/setup-ec2.sh"
    Write-Host "  sudo mv ~/*.jar /opt/mesatech/ && sudo bash ~/ec2/restart.sh"
    exit 0
}

Write-Host "==> Instalando jars y reiniciando servicios" -ForegroundColor Cyan
ssh @ssh $destino "sudo mv ~/bff.jar ~/ms-solicitudes.jar ~/ms-catalogo.jar /opt/mesatech/ && sudo bash ~/ec2/restart.sh"
