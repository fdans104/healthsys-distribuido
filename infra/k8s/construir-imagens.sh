#!/usr/bin/env bash
# Constrói as imagens com os nomes usados nos manifestos (healthsys/<nome>:1.0).
# Rode na raiz do repositório:  bash infra/k8s/construir-imagens.sh
# Docker Desktop (Kubernetes ligado) enxerga essas imagens direto. No minikube, rode antes: eval $(minikube docker-env)
set -euo pipefail
TAG="${TAG:-1.0}"
for s in api-gateway auth-service patient-service record-service triage-service notification-service monitoring-service; do
  echo ">> healthsys/$s:$TAG"
  docker build -t "healthsys/$s:$TAG" "services/$s"
done
docker build -t "healthsys/frontend:$TAG" frontend
docker build -t "healthsys/iot-simulator:$TAG" infra/iot-simulator
echo "Imagens prontas. Agora: kubectl apply -k infra/k8s"
