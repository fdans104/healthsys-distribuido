# Constrói as imagens com os nomes usados nos manifestos (healthsys/<nome>:1.0).
# Rode na raiz do repositório:  powershell -ExecutionPolicy Bypass -File infra/k8s/construir-imagens.ps1
# Docker Desktop (Kubernetes ligado) enxerga essas imagens direto.
$ErrorActionPreference = "Stop"
$tag = if ($env:TAG) { $env:TAG } else { "1.0" }
$servicos = "api-gateway","auth-service","patient-service","record-service","triage-service","notification-service","monitoring-service"
foreach ($s in $servicos) {
    Write-Host ">> healthsys/${s}:$tag"
    docker build -t "healthsys/${s}:$tag" "services/$s"
    if ($LASTEXITCODE -ne 0) { throw "Falha ao construir $s" }
}
docker build -t "healthsys/frontend:$tag" frontend
if ($LASTEXITCODE -ne 0) { throw "Falha ao construir o frontend" }
docker build -t "healthsys/iot-simulator:$tag" infra/iot-simulator
if ($LASTEXITCODE -ne 0) { throw "Falha ao construir o simulador" }
Write-Host "Imagens prontas. Agora: kubectl apply -k infra/k8s"
