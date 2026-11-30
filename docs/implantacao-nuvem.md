# Implantação em nuvem (RNF24)

O HealthSys roda em qualquer Kubernetes, então a mesma configuração de [`infra/k8s`](../infra/k8s/LEIA-ME.md)
serve para **Amazon EKS**, **Azure AKS** ou **Google GKE**. As imagens são geradas pelo CI/CD
([`.github/workflows/ci.yml`](../.github/workflows/ci.yml)) e publicadas no GitHub Container Registry.

## Duas formas de implantar

| Peça | IaaS (nós gerenciados por nós, dentro do cluster) | PaaS (serviço gerenciado do provedor) |
| :--- | :--- | :--- |
| Microsserviços, site e gateway | Kubernetes gerenciado (EKS / AKS / GKE) | — |
| PostgreSQL (4 bancos) | StatefulSet de `10-bancos.yaml` | Amazon RDS / Azure Database for PostgreSQL / Cloud SQL |
| MongoDB | StatefulSet de `10-bancos.yaml` | MongoDB Atlas / Amazon DocumentDB / Azure Cosmos DB (API MongoDB) |
| Redis | Deployment de `10-bancos.yaml` | Amazon ElastiCache / Azure Cache for Redis / Memorystore |
| Kafka | StatefulSet de `11-mensageria.yaml` | Amazon MSK / Azure Event Hubs (API Kafka) / Confluent Cloud |
| Fotos e anexos | PVC ReadWriteMany | Amazon EFS / Azure Files / Filestore |
| Logs (ELK) | Elasticsearch no cluster | Amazon OpenSearch / Elastic Cloud |
| Métricas | Prometheus e Grafana de `40-monitoramento.yaml` | Amazon Managed Prometheus e Grafana / Azure Monitor |

Trocar um componente do cluster por um serviço gerenciado **não muda o código**: basta apontar as variáveis
(`DB_HOST`, `MONGO_URI`, `REDIS_HOST`, `KAFKA_BOOTSTRAP_SERVERS`) no ConfigMap/Secret para o endereço do serviço gerenciado.

## Passo a passo (exemplo com Amazon EKS)

1. Criar o cluster (ex.: `eksctl create cluster --name healthsys --region sa-east-1 --nodes 3`), ou pelo console.
2. Instalar o Ingress Controller (`ingress-nginx`) e o `metrics-server` (para a autoescala).
3. Criar o segredo `KUBECONFIG` no repositório do GitHub com o acesso ao cluster.
4. Rodar o workflow **CI/CD** com a opção *Implantar no Kubernetes*: ele publica as imagens com a versão do commit,
   troca as imagens no `kustomization.yaml` e aplica `kubectl apply -k infra/k8s`.
5. Apontar o domínio para o endereço do Ingress e trocar `healthsys.local` em `21-site.yaml`.

O mesmo vale para o Azure (`az aks create`) e o Google Cloud (`gcloud container clusters create`).

## O que muda em produção (fora do escopo acadêmico)

- HTTPS no Ingress (certificado, ex.: cert-manager + Let's Encrypt) e TLS entre os serviços (service mesh).
- Segredos num cofre (AWS Secrets Manager, Azure Key Vault) em vez do `Secret` do repositório.
- Bancos com backup automático e réplica em outra zona; Kafka com 3 nós.
- Adequação à LGPD: registro de quem acessou cada prontuário, política de retenção e encarregado de dados.
