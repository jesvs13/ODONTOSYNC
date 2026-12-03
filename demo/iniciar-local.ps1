$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
if (!(Test-Path 'target/odontosync.war' -PathType Leaf)) { throw 'Primero ejecuta mvn clean package.' }
docker info --format '{{.ServerVersion}}'
if ($LASTEXITCODE -ne 0) { throw 'Docker no está disponible. No se ha modificado tu Tomcat ni MySQL.' }
function New-DemoSecret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes); [Convert]::ToBase64String($bytes) } finally { $rng.Dispose() }
}
if (!$env:DEMO_MYSQL_PASSWORD) { $env:DEMO_MYSQL_PASSWORD = New-DemoSecret }
if (!$env:DEMO_MYSQL_ROOT_PASSWORD) { $env:DEMO_MYSQL_ROOT_PASSWORD = New-DemoSecret }
# El entorno local se recrea; solo elimina contenedores y volumen del proyecto demo.
docker compose -f demo/compose.yaml down -v
if ($LASTEXITCODE -ne 0) { throw 'No se pudo detener el entorno demo.' }
docker compose -f demo/compose.yaml up -d
if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar el entorno demo.' }
Write-Output 'Demo local: http://localhost:8081/odontosync/demo'
Write-Output 'Consulta docker compose -f demo/compose.yaml logs app para comprobar el arranque.'
