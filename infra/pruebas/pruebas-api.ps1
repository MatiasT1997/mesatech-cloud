# =============================================================================
# MesaTech Cloud - Pruebas minimas contra AWS API Gateway (Windows PowerShell)
#
# Tokens: inicie sesion en React con cada usuario, vaya a "Token y pruebas" y
# copie el Access Token. Luego:
#   $env:TOKEN_CLIENTE  = "eyJ..."
#   $env:TOKEN_OPERADOR = "eyJ..."
#   $env:TOKEN_ADMIN    = "eyJ..."
#   .\infra\pruebas\pruebas-api.ps1 -ApiUrl https://xxxx.execute-api.us-east-1.amazonaws.com
# =============================================================================
param(
    [Parameter(Mandatory = $true)][string]$ApiUrl,
    [string]$Origin = "http://localhost:3000"
)
$ApiUrl = $ApiUrl.TrimEnd("/")
$resultados = @()

function Invocar($metodo, $ruta, $token, $body) {
    $curlArgs = @("-s", "-o", "$env:TEMP\mt_body.txt", "-w", "%{http_code}", "-X", $metodo, "$ApiUrl$ruta",
              "-H", "Content-Type: application/json")
    if ($token) { $curlArgs += @("-H", "Authorization: Bearer $token") }
    if ($body)  {
        $body | Out-File -Encoding ascii "$env:TEMP\mt_req.json"
        $curlArgs += @("--data-binary", "@$env:TEMP\mt_req.json")
    }
    $code = & curl.exe @curlArgs
    $texto = Get-Content "$env:TEMP\mt_body.txt" -Raw -ErrorAction SilentlyContinue
    return @{ Code = [int]$code; Body = $texto }
}

function Probar($nombre, $esperado, $r) {
    $ok = $esperado -contains $r.Code
    $script:resultados += [pscustomobject]@{
        Prueba = $nombre; Esperado = ($esperado -join "/"); Obtenido = $r.Code; Resultado = $(if ($ok) { "OK" } else { "FALLA" })
    }
    $color = if ($ok) { "Green" } else { "Red" }
    Write-Host ("[{0}] {1} -> HTTP {2}" -f $(if ($ok) { "OK" } else { "FALLA" }), $nombre, $r.Code) -ForegroundColor $color
    if ($r.Body) { Write-Host ("      " + $r.Body.Substring(0, [Math]::Min(200, $r.Body.Length))) -ForegroundColor DarkGray }
    return $r
}

Write-Host "`n== Seguridad en API Gateway ==" -ForegroundColor Cyan
Probar "Sin token" @(401) (Invocar GET "/v1/solicitudes/mias" $null) | Out-Null
Probar "JWT invalido (texto cualquiera)" @(401) (Invocar GET "/v1/solicitudes/mias" "abc.def.ghi") | Out-Null
$expirado = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJleHAiOjE2MDAwMDAwMDB9.firma"
Probar "JWT expirado" @(401) (Invocar GET "/v1/solicitudes/mias" $expirado) | Out-Null
if ($env:TOKEN_CLIENTE) {
    $alterado = $env:TOKEN_CLIENTE.Substring(0, $env:TOKEN_CLIENTE.Length - 6) + "abcdef"
    Probar "JWT con firma alterada" @(401) (Invocar GET "/v1/solicitudes/mias" $alterado) | Out-Null
}

Write-Host "`n== CORS (preflight) ==" -ForegroundColor Cyan
$cors = & curl.exe -s -i -X OPTIONS "$ApiUrl/v1/solicitudes" -H "Origin: $Origin" `
    -H "Access-Control-Request-Method: POST" -H "Access-Control-Request-Headers: authorization,content-type"
$permite = $cors | Select-String -Pattern "access-control-allow-origin" -SimpleMatch
Write-Host ($cors | Select-String -Pattern "^HTTP|access-control" | Out-String)
$script:resultados += [pscustomobject]@{ Prueba = "CORS preflight"; Esperado = "allow-origin"; Obtenido = $(if ($permite) { "presente" } else { "ausente" }); Resultado = $(if ($permite) { "OK" } else { "FALLA" }) }

if ($env:TOKEN_CLIENTE) {
    Write-Host "`n== Cliente ==" -ForegroundColor Cyan
    $body = '{"titulo":"Prueba script","descripcion":"Creada desde pruebas-api.ps1","categoriaId":1,"prioridadId":2}'
    $r = Probar "Cliente crea solicitud" @(201) (Invocar POST "/v1/solicitudes" $env:TOKEN_CLIENTE $body)
    $script:idCreada = ($r.Body | ConvertFrom-Json).id
    Probar "Cliente consulta sus solicitudes (v1)" @(200) (Invocar GET "/v1/solicitudes/mias" $env:TOKEN_CLIENTE) | Out-Null
    Probar "Cliente consulta sus solicitudes (v2)" @(200) (Invocar GET "/v2/solicitudes/mias" $env:TOKEN_CLIENTE) | Out-Null
    Probar "Cliente intenta ver todas (no permitido)" @(403) (Invocar GET "/v1/solicitudes" $env:TOKEN_CLIENTE) | Out-Null
    Probar "Cliente intenta cambiar estado (no permitido)" @(403) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_CLIENTE '{"estado":"ASIGNADA"}') | Out-Null
    Probar "Cliente intenta crear categoria (no permitido)" @(403) (Invocar POST "/v1/catalogo/categorias" $env:TOKEN_CLIENTE '{"nombre":"X"}') | Out-Null
}

if ($env:TOKEN_OPERADOR -and $idCreada) {
    Write-Host "`n== Operador y regla de estados ==" -ForegroundColor Cyan
    Probar "Operador ve todas" @(200) (Invocar GET "/v1/solicitudes" $env:TOKEN_OPERADOR) | Out-Null
    Probar "CREADA -> RESUELTA (regla invalida)" @(409) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_OPERADOR '{"estado":"RESUELTA"}') | Out-Null
    Probar "CREADA -> ASIGNADA" @(200) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_OPERADOR '{"estado":"ASIGNADA","comentario":"Tomada"}') | Out-Null
    Probar "ASIGNADA -> RESUELTA (regla invalida)" @(409) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_OPERADOR '{"estado":"RESUELTA"}') | Out-Null
    Probar "ASIGNADA -> EN_PROCESO" @(200) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_OPERADOR '{"estado":"EN_PROCESO"}') | Out-Null
    Probar "EN_PROCESO -> RESUELTA" @(200) (Invocar PATCH "/v1/solicitudes/$idCreada/estado" $env:TOKEN_OPERADOR '{"estado":"RESUELTA","comentario":"Se cambio el toner"}') | Out-Null
    Probar "Operador intenta crear categoria (no permitido)" @(403) (Invocar POST "/v1/catalogo/categorias" $env:TOKEN_OPERADOR '{"nombre":"X"}') | Out-Null
    $r = Probar "Persistencia: la solicitud sigue guardada" @(200) (Invocar GET "/v1/solicitudes/$idCreada" $env:TOKEN_OPERADOR)
}

if ($env:TOKEN_ADMIN) {
    Write-Host "`n== Administrador ==" -ForegroundColor Cyan
    $nombre = "Categoria " + (Get-Date -Format "HHmmss")
    $r = Probar "Admin crea categoria" @(201) (Invocar POST "/v1/catalogo/categorias" $env:TOKEN_ADMIN "{`"nombre`":`"$nombre`"}")
    $idCat = ($r.Body | ConvertFrom-Json).id
    Probar "Admin actualiza categoria" @(200) (Invocar PUT "/v1/catalogo/categorias/$idCat" $env:TOKEN_ADMIN "{`"nombre`":`"$nombre (edit)`",`"activa`":true}") | Out-Null
    Probar "Admin elimina categoria" @(204) (Invocar DELETE "/v1/catalogo/categorias/$idCat" $env:TOKEN_ADMIN) | Out-Null
    Probar "Admin ve todas" @(200) (Invocar GET "/v1/solicitudes" $env:TOKEN_ADMIN) | Out-Null
}

Write-Host "`n== Resumen ==" -ForegroundColor Cyan
$resultados | Format-Table -AutoSize
