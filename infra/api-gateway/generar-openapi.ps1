<#
    MesaTech Cloud - EP2
    Genera el archivo OpenAPI listo para importar en API Gateway,
    reemplazando el marcador BFF_IP por la IP real de la EC2 que aloja el BFF.

    Uso:
        .\generar-openapi.ps1 -BffIp 54.123.45.67

    Luego: consola de API Gateway -> la API -> Export/Import -> importar
    mesatech-api-openapi-final.yaml sobrescribiendo. El stage $default tiene
    auto-deploy, asi que queda activo de inmediato.
#>
param(
    [Parameter(Mandatory = $true)][string]$BffIp
)

$ErrorActionPreference = "Stop"
$plantilla = Join-Path $PSScriptRoot "mesatech-api-openapi-ep2.yaml"
$salida    = Join-Path $PSScriptRoot "mesatech-api-openapi-final.yaml"

if (-not (Test-Path $plantilla)) { throw "No se encontro $plantilla" }

(Get-Content $plantilla -Raw).Replace("BFF_IP", $BffIp) |
    Set-Content -Path $salida -Encoding ascii

$rutas = (Select-String -Path $salida -Pattern '^  "(/.+)":').Matches.Count
Write-Host "Generado: $salida" -ForegroundColor Green
Write-Host "IP del BFF: $BffIp"
Write-Host "Rutas declaradas: $rutas"
