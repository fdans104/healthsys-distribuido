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

## Implantação gratuita na Oracle Cloud (Docker Compose numa VM)

É o caminho usado na apresentação. O plano **Always Free** da Oracle dá uma VM ARM com até 4 núcleos e
24 GB de RAM, sem prazo de validade: memória suficiente para os 20 containers. Roda o mesmo `docker-compose.yml`
do desenvolvimento, com os ajustes de [`docker-compose.nuvem.yml`](../docker-compose.nuvem.yml) por cima:

| Ajuste | Por quê |
| :--- | :--- |
| Só o **Caddy** fica aberto (portas 80 e 443), com HTTPS automático | Uma porta de entrada; sem HTTPS o navegador não liga o modo offline |
| Bancos, Redis, Kafka e serviços sem porta no computador | Nada interno exposto à internet |
| Kafka UI, Prometheus, Mailpit e Mosquitto só em `127.0.0.1` | A equipe acessa por túnel SSH |
| Grafana em `https://DOMINIO/grafana`, com senha própria | Painel acessível na apresentação |
| `JWT_SECRET`, `CPF_SEGREDO`, `ADMIN_SENHA` e `GRAFANA_SENHA` obrigatórios | Os valores padrão estão públicos no GitHub |

### 1. Criar a VM

1. Criar a conta em cloud.oracle.com. O cartão é pedido só para verificação; recursos *Always Free* não são cobrados.
   A **região inicial não muda depois**: escolher *Brazil East (São Paulo)* ou *Brazil Southeast (Vinhedo)*.
2. *Compute > Instances > Create instance*:
   - Imagem: **Ubuntu 22.04 ou 24.04**.
   - Formato: **VM.Standard.A1.Flex** (Ampere, ARM) com **4 OCPU e 24 GB** (2 OCPU e 12 GB também bastam).
   - Baixar a chave SSH privada gerada.
   - Se aparecer *Out of host capacity*, tentar outro *availability domain* ou mais tarde.
3. Na sub-rede da VM, em *Security List > Add Ingress Rules*: liberar **TCP 80 e 443** de `0.0.0.0/0`
   (e UDP 443, opcional, para HTTP/3). A porta 22 (SSH) já vem liberada.

### 2. Domínio gratuito

- **DuckDNS** (recomendado): entrar em duckdns.org, criar um subdomínio (ex.: `healthsys`) e apontar para o IP público da VM.
  O endereço fica `healthsys.duckdns.org`.
- Sem cadastro: `<IP-com-traços>.sslip.io` (ex.: `144-22-10-20.sslip.io`). Funciona, mas o limite de certificados do
  Let's Encrypt é dividido com todos que usam o sslip.io, então pode falhar.

### 3. Preparar a VM

```bash
ssh -i chave.key ubuntu@IP_DA_VM

# Docker e Compose
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker ubuntu
exit                                   # sair e entrar de novo para valer o grupo docker
ssh -i chave.key ubuntu@IP_DA_VM

# O Ubuntu da Oracle tem um firewall interno além da Security List: liberar 80 e 443 nele também.
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p udp --dport 443 -j ACCEPT
sudo netfilter-persistent save
```

### 4. Subir o HealthSys

```bash
git clone https://github.com/<usuario>/<repositorio>.git healthsys
cd healthsys

cp .env.nuvem.exemplo .env
openssl rand -base64 48               # rodar uma vez para cada segredo e colar no .env
nano .env                             # DOMINIO, JWT_SECRET, CPF_SEGREDO, ADMIN_SENHA, GRAFANA_SENHA

docker compose -f docker-compose.yml -f docker-compose.nuvem.yml up -d --build
```

A primeira subida compila os 7 serviços e leva de 10 a 20 minutos. Para acompanhar:

```bash
docker compose -f docker-compose.yml -f docker-compose.nuvem.yml ps
docker compose -f docker-compose.yml -f docker-compose.nuvem.yml logs -f caddy   # certificado HTTPS
```

O `.env` copiado do modelo já traz `COMPOSE_FILE=docker-compose.yml:docker-compose.nuvem.yml`: daqui em diante,
`docker compose ps`, `logs` e `up -d` já usam os dois arquivos, sem repetir os `-f`.

### 5. Conferir

| Endereço | O que deve aparecer |
| :--- | :--- |
| `https://DOMINIO` | Tela de login (cadeado de HTTPS no navegador). Entrar com `admin@healthsys.com` e a `ADMIN_SENHA` |
| `https://DOMINIO/grafana` | Grafana (usuário `admin`, senha `GRAFANA_SENHA`) |
| Túnel SSH (abaixo) | Kafka UI, Prometheus e Mailpit |

```bash
# No computador da equipe:
ssh -i chave.key -L 8090:localhost:8090 -L 9090:localhost:9090 -L 8025:localhost:8025 ubuntu@IP_DA_VM
# Kafka UI: http://localhost:8090 · Prometheus: http://localhost:9090 · Mailpit (e-mails): http://localhost:8025
```

### 6. Atualizar depois de um novo commit

```bash
cd healthsys
git pull
docker compose up -d --build          # com COMPOSE_FILE no .env
```

### Cuidados

- **Só dados de teste** na nuvem (LGPD): nada de pacientes reais.
- A Oracle pode recuperar VMs *Always Free* que ficam dias quase paradas. Com o sistema rodando o risco é pequeno,
  mas conferir a VM na véspera da apresentação.
- `ADMIN_SENHA` só vale na **primeira** subida, quando o administrador é criado. Depois, trocar a senha pelo sistema.
- Trocar `CPF_SEGREDO` depois de cadastrar pacientes deixa os CPFs antigos ilegíveis.
- Imagens: a VM é ARM. As imagens usadas têm versão ARM; se alguma falhar no `pull` ("no matching manifest"),
  é ela que precisa de outra tag.

## O que muda em produção (fora do escopo acadêmico)

- HTTPS no Ingress (certificado, ex.: cert-manager + Let's Encrypt) e TLS entre os serviços (service mesh).
- Segredos num cofre (AWS Secrets Manager, Azure Key Vault) em vez do `Secret` do repositório.
- Bancos com backup automático e réplica em outra zona; Kafka com 3 nós.
- Adequação à LGPD: registro de quem acessou cada prontuário, política de retenção e encarregado de dados.
