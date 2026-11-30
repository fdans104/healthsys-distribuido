# HealthSys no Kubernetes

Manifestos para rodar o sistema inteiro num cluster Kubernetes (RNF12 a RNF15, RNF08, RNF24).
Funciona no Kubernetes do **Docker Desktop**, no **minikube** e em clusters gerenciados na nuvem
(Amazon EKS, Azure AKS, Google GKE; ver [`docs/implantacao-nuvem.md`](../../docs/implantacao-nuvem.md)).

| Arquivo | O que cria |
| :--- | :--- |
| `00-namespace.yaml` | Namespace `healthsys` |
| `01-configuracao.yaml` | ConfigMap com os endereços (por nome, nunca por IP) e Secret com senhas e o segredo do JWT |
| `02-permissoes.yaml` | Conta do API Gateway com permissão de leitura para descobrir os pods (Spring Cloud Kubernetes) |
| `10-bancos.yaml` | 4 PostgreSQL, MongoDB e Redis, com volumes persistentes |
| `11-mensageria.yaml` | Kafka, Mosquitto (MQTT) e Mailpit |
| `20-servicos.yaml` | Os 7 microsserviços, com health checks do Actuator e limites de recursos |
| `21-site.yaml` | Site (React + nginx), simulador IoT e Ingress |
| `30-escala.yaml` | Autoescala (HPA) e PodDisruptionBudget dos serviços críticos |
| `40-monitoramento.yaml` | Prometheus (descobre os pods sozinho) e Grafana |

## Como subir (Docker Desktop)

1. Docker Desktop → Settings → Kubernetes → **Enable Kubernetes**. Reserve pelo menos 8 GB de memória.
2. Na raiz do repositório, construa as imagens:
   ```powershell
   powershell -ExecutionPolicy Bypass -File infra/k8s/construir-imagens.ps1   # Windows
   bash infra/k8s/construir-imagens.sh                                         # Linux/Mac
   ```
3. Aplique os manifestos e carregue o painel do Grafana e os alertas:
   ```bash
   kubectl apply -k infra/k8s
   kubectl -n healthsys create configmap grafana-paineis --from-file=infra/monitoring/grafana/dashboards/healthsys.json
   kubectl -n healthsys create configmap prometheus-alertas --from-file=infra/monitoring/alertas.yml
   ```
4. Acompanhe até tudo ficar `Running` e `READY 1/1` (os serviços Java levam 1 a 2 minutos):
   ```bash
   kubectl -n healthsys get pods -w
   ```
5. Abra o site:
   ```bash
   kubectl -n healthsys port-forward svc/frontend 3000:80
   ```
   http://localhost:3000 (admin@healthsys.com / admin123). Grafana: `kubectl -n healthsys port-forward svc/grafana 3001:3000`.

> **minikube:** antes do passo 2, rode `eval $(minikube docker-env)` para as imagens irem direto para o minikube,
> e `minikube addons enable metrics-server` para a autoescala funcionar.

## O que demonstrar

| Requisito | Comando | O que acontece |
| :--- | :--- | :--- |
| RNF13 escala horizontal | `kubectl -n healthsys scale deploy/patient-service --replicas=4` | 4 pods; o gateway passa a distribuir entre eles sozinho (descoberta pelo Spring Cloud Kubernetes) |
| RNF13 autoescala | `kubectl -n healthsys get hpa` durante o teste de carga | O HPA cria pods quando a CPU passa de 70% |
| RNF14 alta disponibilidade | `kubectl -n healthsys delete pod -l app=patient-service --wait=false` e continue usando o site | As chamadas vão para a outra réplica; o Kubernetes recria o pod; ninguém precisa fazer login de novo (o JWT é validado em cada serviço) |
| RNF15 health check | `kubectl -n healthsys describe pod <pod>` | Readiness e liveness em `/actuator/health/readiness` e `/liveness`; pod não pronto sai do balanceamento |
| RNF12 reinício automático | `kubectl -n healthsys exec deploy/triage-service -- kill 1` | O container é reiniciado (coluna RESTARTS) |
| RNF08 descoberta | `kubectl -n healthsys logs deploy/api-gateway \| grep -i kubernetes` | As rotas usam `lb://<serviço>`: nada de IP fixo |

## Observações

- As rotas do gateway usam `lb://nome-do-servico` (variáveis em `20-servicos.yaml`). O Spring Cloud Kubernetes lista
  só os pods **prontos** (readiness OK), então uma instância com falha deixa de receber chamadas sozinha.
- `notification-service` e `monitoring-service` ficam com 1 réplica (WebSocket e assinatura MQTT); o Kubernetes
  os reinicia se caírem.
- Os segredos em `01-configuracao.yaml` são de desenvolvimento. Em produção vêm de um cofre de segredos do provedor.
- `enableServiceLinks: false` em todos os pods: evita que o Kubernetes crie variáveis como `REDIS_PORT=tcp://...`,
  que confundiriam a configuração do Spring e do Kafka.
