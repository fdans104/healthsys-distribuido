# 🏥 HealthSys Distribuído

[![Arquitetura](https://img.shields.io/badge/Arquitetura-Microsservi%C3%A7os-blue)](#-como-as-peças-conversam)
[![Docker](https://img.shields.io/badge/Docker-Pronto-green)](docker-compose.yml)
[![Status](https://img.shields.io/badge/Sprint_2-Conclu%C3%ADda-success)](#-status-do-projeto)
[![Status](https://img.shields.io/badge/Sprint_3-Conclu%C3%ADda-success)](#-status-do-projeto)
[![Status](https://img.shields.io/badge/Sprint_4-Conclu%C3%ADda-success)](#-status-do-projeto)
[![CI/CD](https://img.shields.io/badge/CI%2FCD-GitHub_Actions-blue)](.github/workflows/ci.yml)

Plataforma de Gestão Hospitalar baseada em Arquitetura Distribuída, desenvolvida para apoiar hospitais no gerenciamento de pacientes, prontuários eletrônicos, triagens e leitos, com foco em alta disponibilidade e tolerância a falhas.

> Projeto acadêmico. Os limites de alerta dos sinais vitais são simplificados, só para demonstração, e o ambiente usa senhas de desenvolvimento. Num hospital de verdade, os limites seguem o protocolo clínico da instituição e o sistema precisaria de homologação, HTTPS, gestão de segredos e adequação à LGPD.

---

## 📁 Estrutura do Repositório

- **`services/`**: um microsserviço Spring Boot (Java 17) por pasta, cada um com o seu banco.
  - `api-gateway` (8080): ponto único de entrada: roteamento, validação do JWT e circuit breaker. ✅
  - `auth-service` (8081, gRPC 9091): usuários, perfis, profissionais de saúde (CRM/COREN) e login com JWT (PostgreSQL). Também responde por **gRPC** aos outros serviços. ✅
  - `patient-service` (8082): cadastro de pacientes e ficha clínica (PostgreSQL + cache Redis). ✅
  - `record-service` (8083): prontuário eletrônico: consultas, exames e medicamentos (MongoDB). ✅
  - `triage-service` (8084): serviço de atendimento: fila de triagem, classificação de risco, agenda de consultas e escala de plantão (PostgreSQL). ✅
  - `notification-service` (8085): notificações assíncronas (consome o Kafka) e **mensagens entre profissionais** (RF17), entregues em tempo real por **WebSocket** (MongoDB). ✅
  - `monitoring-service` (8086): leitos, ocupação, sinais vitais via MQTT (IoT) e alertas (PostgreSQL). ✅
- **`frontend/`**: aplicação web (React + Vite, servida por nginx). ✅
- **`infra/`**:
  - `db/`: scripts de inicialização dos bancos.
  - `mqtt/`: configuração do broker MQTT (Mosquitto).
  - `iot-simulator/`: simulador dos monitores dos leitos (Python), que publica sinais vitais via MQTT.
  - `monitoring/`: Prometheus (coleta de métricas e alertas) e Grafana (painel "HealthSys" já pronto).
  - `seed/`: gerador de 10.000 pacientes fictícios (Python), para testar desempenho.
  - `logs/`: Filebeat, Logstash e Kibana (ELK Stack) para os logs centralizados.
  - `k8s/`: implantação completa em Kubernetes (Deployments, health checks, autoescala, Spring Cloud Kubernetes). Ver [`infra/k8s/LEIA-ME.md`](infra/k8s/LEIA-ME.md).
- **`testes-carga/`**: teste de carga com k6 (cenários de fumaça, carga e estresse) e os resultados.
- **`.github/workflows/`**: CI/CD (build, testes, padrão de commits, imagens Docker e implantação).
- **`testes-falhas/`**: script que derruba cada peça do sistema e confere que o resto continua funcionando.
- **`docs/`**: diagramas, documentação de arquitetura, [implantação em nuvem](docs/implantacao-nuvem.md) e o [mapa da ficha de avaliação](docs/ficha-de-avaliacao.md).

---

## 🧭 Como as peças conversam

```mermaid
flowchart LR
    Browser([Navegador]) -->|":3000"| Nginx[frontend<br/>nginx + React]
    Nginx -->|"/api/**"| GW[api-gateway :8080<br/>JWT · circuit breaker]
    GW --> Auth[auth-service :8081]
    GW --> Pat[patient-service :8082]
    GW --> Rec[record-service :8083]
    GW --> Tri[triage-service :8084]
    GW --> Not[notification-service :8085]
    GW --> Mon[monitoring-service :8086]
    Rec -.->|"REST + retry + circuit breaker"| Pat
    Tri -.->|"REST + retry + circuit breaker"| Pat
    Tri -.->|"confere o médico"| Auth
    Mon -.->|"REST + retry + circuit breaker"| Pat
    Tri ==>|"triagem.eventos"| K{{Kafka}}
    Rec ==>|"prontuario.eventos"| K
    Mon ==>|"monitoramento.eventos"| K
    K ==> Not
    Not -.->|"gRPC: confere o destinatário"| Auth
    Not -.->|"tempo real (WebSocket)"| Browser
    IoT[Monitores dos leitos<br/>simulador IoT] -->|"MQTT"| MQ{{Mosquitto}}
    MQ --> Mon
    Auth --> PGA[(PostgreSQL<br/>auth)]
    Pat --> PGP[(PostgreSQL<br/>pacientes)]
    Pat --> RD[(Redis<br/>cache)]
    Rec --> MG[(MongoDB<br/>prontuários)]
    Tri --> PGT[(PostgreSQL<br/>triagem)]
    Not --> MGN[(MongoDB<br/>notificações)]
    Mon --> PGM[(PostgreSQL<br/>monitoramento)]
```

1. **Login:** o `auth-service` confere a senha (BCrypt) e devolve um token JWT (HS256, 8 h) com o id, o nome e o perfil.
2. **Toda chamada** leva o token. O gateway barra quem não tem token válido, e **cada serviço confere o token de novo, localmente**: se o `auth-service` cair, quem já está logado continua trabalhando.
3. **Comunicação síncrona (REST):** prontuário, triagem e monitoramento perguntam ao `patient-service` se o paciente existe, repassando o token.
4. **Comunicação assíncrona (Kafka):** cada mudança importante vira um **evento**. O `notification-service` consome os eventos e avisa quem precisa agir, em tempo real.
5. **Comunicação interna por gRPC (RNF04):** para conferir quem vai receber uma mensagem, o `notification-service` chama o `auth-service` por gRPC (contrato em `src/main/proto/profissionais.proto`), repassando o token do usuário no metadado `authorization`. Tem prazo de 5 s e circuit breaker.
6. **Tempo real por WebSocket (RNF06):** cada tela abre **uma** conexão WebSocket (`/api/v1/notificacoes/ws`) por onde chegam notificações e mensagens, sem atualizar a página. Se o WebSocket for bloqueado, a tela usa Server-Sent Events como plano B.
7. **IoT (MQTT):** os monitores dos leitos publicam os sinais vitais a cada 3 segundos; o `monitoring-service` mostra ao vivo e gera alertas.
8. **Banco por serviço (RNF09):** nenhum serviço lê o banco do outro.
9. **Migrações com Flyway:** cada serviço com PostgreSQL (auth, patient, triage, monitoring) é dono do seu esquema, versionado em `src/main/resources/db/migration` (`V1__esquema_inicial.sql`, `V2__...`). O Flyway aplica as migrações pendentes ao iniciar o serviço e registra o histórico na tabela `flyway_schema_history`. Para conferir: `docker exec healthsys-postgres-auth psql -U auth_user -d healthsys_auth -c "select version, description, success from flyway_schema_history"`.

### Permissões por perfil

Pensadas como num hospital: a recepção abre a ficha e coloca o paciente na fila, a enfermagem faz a triagem, aplica vacinas, registra os atendimentos de enfermagem e cuida dos leitos, o médico atende, pede exames e prescreve, e o dado clínico só é visto por profissionais de saúde (RN18, RNF17). O administrador cuida da estrutura (usuários, unidades, leitos, escala) e vê só números agregados, nunca dados clínicos.

| Ação | ADMIN | RECEPCIONISTA | MEDICO | ENFERMEIRO |
| :--- | :---: | :---: | :---: | :---: |
| Gerenciar usuários (RF01), desativar e reativar contas | ✅ | ❌ | ❌ | ❌ |
| Listar profissionais ativos (nome, registro e especialidade) | ✅ | ✅ | ✅ | ✅ |
| Marcar e cancelar consultas, emitir comprovante e fazer check-in | ❌ | ✅ | ❌ | ❌ |
| Ver o calendário de consultas | ❌ | ✅ | ✅ (só as suas) | ❌ |
| Concluir consulta | ❌ | ❌ | ✅ (só as suas) | ❌ |
| Relatório de comparecimento (sem nomes de pacientes) | ✅ | ❌ | ✅ | ❌ |
| Buscar pacientes e ver dados cadastrais (RF04) | ✅ | ✅ | ✅ | ✅ |
| Cadastrar e editar dados do paciente (RF03, RF05) | ❌ | ✅ | ❌ | ❌ |
| Excluir paciente (só se não tiver registros clínicos nem laudos) | ✅ | ❌ | ❌ | ❌ |
| Enviar e ver foto, documentos e termos do paciente | ❌ | ✅ | ✅ | ✅ |
| Enviar e ver laudos anexados | ❌ | ❌ | ✅ | ✅ |
| Exportar a lista (CSV) e a ficha cadastral (PDF) | ✅ | ✅ | ✅ | ✅ |
| Exportar a parte clínica da ficha e o prontuário (PDF) | ❌ | ❌ | ✅ | ✅ |
| Ver histórico clínico, alergias, vacinas e atendimentos (RF07) | ❌ | ❌ | ✅ | ✅ |
| Registrar atendimento (RF06) | ❌ | ❌ | ✅ (consulta, retorno, urgência, emergência) | ✅ (atendimento de enfermagem) |
| Registrar vacina aplicada (RF09) | ❌ | ❌ | ❌ | ✅ |
| Registrar alergia (RF08) | ❌ | ❌ | ✅ | ✅ |
| Consultar o prontuário eletrônico (RF10) | ❌ | ❌ | ✅ | ✅ |
| Registrar consulta no prontuário (RF11) | ❌ | ❌ | ✅ | ❌ |
| Solicitar exame (RF12) | ❌ | ❌ | ✅ | ❌ |
| Registrar resultado de exame (RF12) | ❌ | ❌ | ✅ | ✅ |
| Prescrever e suspender medicamento (RF13) | ❌ | ❌ | ✅ | ❌ |
| Abrir triagem (colocar o paciente na fila) | ❌ | ✅ | ❌ | ✅ |
| Ver a fila de triagem | ❌ | ✅ (sem sinais vitais) | ✅ | ✅ |
| Avaliar sinais vitais e classificar risco (RF14, RF15) | ❌ | ❌ | ❌ | ✅ |
| Chamar para atendimento e finalizar triagem (RF16) | ❌ | ❌ | ✅ | ❌ |
| Cancelar triagem (ex.: paciente desistiu) | ❌ | ✅ | ✅ | ✅ |
| Ver a ocupação dos leitos | ✅ (sem nome do paciente) | ✅ | ✅ | ✅ |
| Cadastrar e remover leitos | ✅ | ❌ | ❌ | ❌ |
| Internar e dar alta do leito | ❌ | ❌ | ✅ | ✅ |
| Confirmar a higienização do leito | ❌ | ❌ | ❌ | ✅ |
| Ver sinais vitais ao vivo e reconhecer alertas | ❌ | ❌ | ✅ | ✅ |
| Receber notificações (RF18) | ❌ | ✅ | ✅ | ✅ |
| Trocar mensagens sobre pacientes com a equipe (RF17) | ❌ | ❌ | ✅ | ✅ |
| Trabalhar sem conexão: triagem, cadastro, alergias, vacinas e atendimentos (RF22) | ❌ | ✅ | ✅ | ✅ |

As regras ficam no servidor (`SecurityConfig` de cada serviço); a tela só esconde o que o perfil não pode usar (`frontend/src/permissoes.js`).

---

## 🏢 Multiunidade

A rede tem várias unidades (o Flyway cria **Hospital Central** e **UPA Norte**; o ADMIN cadastra outras na tela Usuários).

- **Único na rede:** o paciente, o cadastro e o prontuário (como o Cartão SUS).
- **Por unidade:** triagem, leitos, monitores e alertas, agenda, escala, notificações e relatórios.
- Cada usuário pertence a uma unidade. O login coloca `unidadeId` e `unidadeNome` no token, e cada serviço filtra por ele: registro de outra unidade responde **404**.
- Os eventos do Kafka levam `unidadeId`; o aviso por perfil só chega a quem é daquela unidade.
- O mesmo código de leito ou de sala pode existir em unidades diferentes. Monitores de outras unidades publicam em `healthsys/unidades/<id>/leitos/<código>/sinais`.

Para demonstrar: cadastre um usuário da UPA Norte, entre com ele numa janela anônima e compare a fila, os leitos e a agenda.

## ⚖️ Escala horizontal (réplicas)

```powershell
docker compose up -d --scale patient-service=3 --scale triage-service=2 --scale record-service=2
```

- O DNS do Docker distribui as chamadas entre as réplicas; o Prometheus coleta cada uma separadamente.
- **Caixa de saída sem envio duplicado:** no PostgreSQL, `FOR UPDATE SKIP LOCKED`; no MongoDB, reserva atômica com `findAndModify`.
- Os 3 consumidores por grupo aproveitam as 3 partições de cada tópico do Kafka.
- **Não escalar** o `notification-service`: a conexão WebSocket fica presa a uma réplica e outra poderia consumir o aviso (a solução seria Redis Pub/Sub entre réplicas). O `monitoring-service` também fica com uma réplica, porque assina o MQTT.

### 10.000 pacientes de carga

```powershell
docker compose run --rm --build seed-pacientes
```

Gera CPFs válidos e insere com `COPY`. Rodar de novo não duplica. Para apagar: `DELETE FROM pacientes WHERE email LIKE '%@carga.exemplo';`.

## 📈 Relatórios

Aba **Relatórios** (ADMIN e MEDICO), com período de hoje, 7 ou 30 dias, gráficos, tabela, **Baixar CSV** e **Imprimir / PDF**. Só números agregados e nomes de profissionais, nunca de pacientes (LGPD).

| Rota (`GET`, com `?inicio=AAAA-MM-DD&fim=AAAA-MM-DD`) | Conteúdo |
| :--- | :--- |
| `/api/v1/triagens/relatorio` | Volume por risco e por dia, tempo médio de espera, avaliações por profissional |
| `/api/v1/leitos/relatorio` | Ocupação média e por dia, permanência média, alertas por gravidade |
| `/api/v1/agenda/relatorios/comparecimento` (e `.csv`) | Presentes, faltas e absenteísmo por médico |
| `/api/v1/agenda/relatorios/plantoes` (só ADMIN) | Horas escaladas e cumpridas, atrasos e ausências |
| `/api/v1/prontuarios/relatorio/produtividade` | Consultas, exames e prescrições por profissional |
| `/api/v1/pacientes/relatorio` | Cadastros por mês e por faixa etária (rede inteira) |

> A espera da triagem e o histórico de internações começam a ser medidos a partir desta versão.

## 🗓️ Escala de plantão

Aba **Escala**: o ADMIN arrasta no calendário para escalar médicos e enfermeiros; o próprio profissional registra entrada (de 60 minutos antes até o fim) e saída, também pelo cartão "Meu plantão de hoje".

| Método | Rota | Acesso |
| :--- | :--- | :--- |
| `GET` | `/api/v1/agenda/plantoes?inicio=&fim=&setor=&profissionalId=` | Todos |
| `POST` | `/api/v1/agenda/plantoes` | ADMIN. Corpo: `{ "profissionalId": 3, "setor": "UTI", "inicio": "2026-12-01T07:00", "fim": "2026-12-01T13:00" }` |
| `DELETE` | `/api/v1/agenda/plantoes/{id}` | ADMIN (só plantão que não começou) |
| `PUT` | `/api/v1/agenda/plantoes/{id}/entrada` e `/saida` | O próprio profissional |

Ninguém fica em dois plantões ao mesmo tempo (constraint de exclusão no PostgreSQL). Sem entrada 15 minutos depois do início, o plantão vira `AUSENTE` e médicos e enfermagem são avisados. Unidades: `GET/POST/PUT/DELETE /api/v1/unidades` (ADMIN).

## 📨 Mensageria (Kafka)

| Tópico | Quem publica | Eventos |
| :--- | :--- | :--- |
| `paciente.eventos` | patient-service | `PACIENTE_CRIADO`, `PACIENTE_ATUALIZADO`, `PACIENTE_REMOVIDO` |
| `triagem.eventos` | triage-service | `TRIAGEM_ABERTA`, `TRIAGEM_AVALIADA`, `TRIAGEM_STATUS_ALTERADO`, `CONSULTA_AGENDADA`, `PACIENTE_CHECKIN`, `PACIENTE_FALTOU` |
| `prontuario.eventos` | record-service | `CONSULTA_REGISTRADA`, `EXAME_SOLICITADO`, `EXAME_RESULTADO_REGISTRADO`, `MEDICAMENTO_PRESCRITO`, `MEDICAMENTO_SUSPENSO` |
| `monitoramento.eventos` | monitoring-service | `ALERTA_SINAIS_VITAIS`, `LEITO_OCUPADO`, `LEITO_LIBERADO`, `LEITO_HIGIENIZADO` |
| `*.DLT` | consumidores (notification, triage e monitoring) | Mensagens que não puderam ser processadas (dead letter topic), para análise |

Todos os eventos têm o mesmo formato:

```json
{
  "eventoId": "b95ce51e-19fa-45f6-ab87-aac687393405",
  "tipo": "TRIAGEM_AVALIADA",
  "origem": "triage-service",
  "ocorridoEm": "2026-11-22T10:00:00Z",
  "pacienteId": 1,
  "pacienteNome": "Maria Silva",
  "autor": { "id": 8, "nome": "Enf. Bruno", "perfil": "ENFERMEIRO" },
  "dados": { "triagemId": 10, "classificacaoRisco": "CRITICO" }
}
```

- **Nenhum evento se perde (caixa de saída / transactional outbox):** o evento é gravado no banco do serviço junto com a mudança. Um publicador envia para o Kafka a cada 2 segundos e só marca como enviado depois da confirmação. Se o Kafka estiver fora, os eventos esperam e são enviados quando ele volta.
- **Ordem:** a chave da mensagem é o id do paciente, então os eventos de um mesmo paciente chegam na ordem.
- **Sem repetição:** a entrega é "pelo menos uma vez"; o `notification-service` usa o `eventoId` como id da notificação, então um evento repetido não gera aviso duplicado.
- **Mensagem com defeito:** depois das novas tentativas vai para o tópico `.DLT`, sem travar a fila.
- **Nome do paciente nas cópias:** triagens e leitos guardam o nome do paciente. Quando o cadastro é corrigido (`PACIENTE_ATUALIZADO`), o `triage-service` e o `monitoring-service` atualizam a cópia. Os eventos de paciente não levam CPF nem outro dado além do necessário (id, nome, nascimento e sexo).
- Para ver os tópicos e as mensagens: **Kafka UI** em http://localhost:8090.

## 📡 IoT: monitores dos leitos (MQTT)

- Cada monitor publica no tópico `healthsys/leitos/<CÓDIGO>/sinais` (ex.: `healthsys/leitos/UTI-01/sinais`):
  `{"frequenciaCardiaca":82,"saturacao":97,"temperatura":36.8,"pressaoSistolica":120,"pressaoDiastolica":80,"medidoEm":"..."}`
- O `iot-simulator` simula os 12 leitos iniciais (UTI-01 a 04, ENF-01 a 06, EMG-01 e 02). De vez em quando um paciente "piora" sozinho. Para provocar de propósito:
  `docker exec healthsys-mosquitto mosquitto_pub -t healthsys/simulador/comando -m "piorar UTI-01"` (e `"normalizar UTI-01"` para voltar).
- O `monitoring-service` só acompanha leitos **ocupados**, guarda a última leitura em memória e grava apenas os alertas.
- Limites usados (simplificados para demonstração):

| Sinal | Atenção | Crítico |
| :--- | :--- | :--- |
| Saturação (SpO₂) | abaixo de 94% | abaixo de 90% |
| Frequência cardíaca | acima de 110 ou abaixo de 50 bpm | acima de 130 ou abaixo de 40 bpm |
| Temperatura | 38,0 °C ou mais, ou abaixo de 35 °C | 39,5 °C ou mais, ou abaixo de 34 °C |
| Pressão sistólica | 160 ou mais, ou abaixo de 90 mmHg | 180 ou mais, ou abaixo de 80 mmHg |

- Sem "chuva de alertas": um alerta aberto não se repete a cada leitura; só um novo se piorar de Atenção para Crítico. Depois de reconhecido, espera 5 minutos antes de repetir.
- Monitor sem mandar leitura há mais de 15 segundos: a tela mostra "sem sinal do monitor".

## 🛡️ Resiliência e tolerância a falhas

| Mecanismo | Onde | O que faz |
| :--- | :--- | :--- |
| Circuit breaker | Gateway (uma rota por serviço) | Serviço fora: responde `503` na hora. Com 50% de falhas nas últimas 10 chamadas, abre por 10 s e depois testa com 2 chamadas. |
| Timeout + nova tentativa + circuit breaker | Prontuário, triagem e monitoramento → pacientes | Timeout de 2 s para conectar e 3 s para responder; 3 tentativas só em falha de rede ou 5xx; circuito abre com 50% de falhas. "Paciente não encontrado" não conta como falha. |
| Caixa de saída (outbox) | Triagem, prontuário e monitoramento | Kafka fora: os eventos ficam guardados e são enviados depois. |
| Consumidor com DLT | Notificações | Mensagem com problema vai para o `.DLT` depois de 5 tentativas. |
| Cache tolerante | Pacientes | Redis fora: lê direto do PostgreSQL. |
| Reconexão automática | Monitoramento e simulador | Broker MQTT fora: tentam de novo a cada poucos segundos. |
| Tela em tempo real com plano B | Site | Canal WebSocket caiu: reconecta sozinho; se o WebSocket for bloqueado, usa SSE; enquanto isso, confere a lista a cada 30 s. |
| Operação offline | Site | Sem conexão: registros vão para a fila local e são sincronizados quando a conexão volta (RF22). |
| Prazo + circuit breaker no gRPC | Notificações → auth | 5 s por chamada; com 50% de falhas o circuito abre por 10 s e a resposta é 503 na hora. |
| Validação local do JWT | Todos os serviços | Login fora: quem já está logado continua trabalhando. |

Os testes estão em [`testes-falhas/`](testes-falhas/LEIA-ME.md): um script derruba cada peça e confere o comportamento (cenários A a G), e há testes automáticos de resiliência em cada serviço.

## 📊 Monitoramento (Prometheus e Grafana)

- **Grafana:** http://localhost:3001 (admin / admin). O painel **HealthSys** abre direto e mostra: serviços no ar, requisições por segundo, tempo de resposta (p95), erros 5xx, estado dos circuit breakers, fila da triagem por risco, ocupação dos leitos, alertas dos monitores, eventos esperando o Kafka, notificações e memória.
- **Prometheus:** http://localhost:9090. Coleta `/actuator/prometheus` de todos os serviços a cada 10 s. Alertas em http://localhost:9090/alerts: serviço fora do ar, circuito aberto, eventos acumulados sem Kafka, monitores desconectados e muitos erros 5xx.
- **Kafka UI:** http://localhost:8090.

---

## 🚀 Como Executar Localmente

Toda a stack (bancos, cache, monitoramento, backend e frontend) é containerizada. Não é preciso instalar banco de dados, Java, Maven ou Node.js na máquina: a compilação do backend e o build do frontend acontecem dentro do Docker.

### Pré-requisitos
- [Docker Desktop](https://www.docker.com/products/docker-desktop) instalado e em execução (Status: *Engine running*).
- Terminal (PowerShell, Bash ou CMD).

### 1. Iniciar os Serviços
Na raiz do repositório, execute o comando abaixo para montar as imagens e subir tudo em segundo plano:
```bash
docker compose up -d --build
```
> Na primeira execução o build leva alguns minutos (download das dependências Maven e npm). Os testes automatizados de cada serviço rodam durante o build; se algum falhar, a imagem não é gerada.

> **Bancos separados:** cada serviço tem o seu banco. Se você já subiu uma versão anterior do projeto, rode `docker compose down -v --remove-orphans` antes de subir de novo (isso apaga os dados de teste).

> **Atualizando de uma versão anterior (sem apagar dados):** as migrações do Flyway rodam sozinhas. O que existia passa a pertencer à unidade 1 (Hospital Central). Quem estava logado precisa **sair e entrar de novo** para o token levar a unidade.

> **Extras opcionais:** `--profile logs` liga o ELK (logs centralizados) e `--profile carga` o teste de carga. O Kubernetes está em [`infra/k8s`](infra/k8s/LEIA-ME.md).

> **Memória:** são 20 containers (7 serviços Java, 4 PostgreSQL, MongoDB, Redis, Kafka, Kafka UI, Mosquitto, simulador, Prometheus, Grafana e o site). Reserve pelo menos 8 GB de memória para o Docker Desktop (Settings → Resources).

### 2. Verificar o Status
Verificar se todos os containers subiram corretamente:
```bash
docker compose ps
```

### 3. Acessos e Credenciais

**Login padrão do sistema:** `admin@healthsys.com` / `admin123` (criado automaticamente pelo `auth-service`; pode ser alterado pelas variáveis `ADMIN_EMAIL` e `ADMIN_SENHA`).

| Serviço | Endereço | Usuário / Admin | Senha | Database Interno |
| :--- | :--- | :--- | :--- | :--- |
| **Frontend (Web)** | `http://localhost:3000` | `admin@healthsys.com` | `admin123` | - |
| **API Gateway** | `http://localhost:8080` | - | - | - |
| **Auth Service (API)** | `http://localhost:8081` · Swagger: `/swagger-ui.html` | - | - | `healthsys_auth` |
| **Patient Service (API)** | só pelo gateway (pode ter réplicas) | - | - | `healthsys_patients` |
| **Record Service (API)** | só pelo gateway (pode ter réplicas) | - | - | `healthsys_records` |
| **Triage Service (API)** | só pelo gateway (pode ter réplicas) | - | - | `healthsys_triage` |
| **Notification Service (API)** | `http://localhost:8085` · Swagger: `/swagger-ui.html` | - | - | `healthsys_notifications` |
| **Monitoring Service (API)** | `http://localhost:8086` · Swagger: `/swagger-ui.html` | - | - | `healthsys_monitoring` |
| **PostgreSQL (auth)** | `localhost:5432` | `auth_user` | `auth_pass` | `healthsys_auth` |
| **PostgreSQL (pacientes)** | `localhost:5433` | `patient_user` | `patient_pass` | `healthsys_patients` |
| **PostgreSQL (triagem)** | `localhost:5434` | `triage_user` | `triage_pass` | `healthsys_triage` |
| **PostgreSQL (monitoramento)** | `localhost:5435` | `monitoring_user` | `monitoring_pass` | `healthsys_monitoring` |
| **Kafka UI** | `http://localhost:8090` | - | - | - |
| **MQTT (Mosquitto)** | `localhost:1883` | sem senha (só desenvolvimento) | - | - |
| **MongoDB** | `localhost:27017` | `mongouser` | `mongopass` | `healthsys_records` e `healthsys_notifications` |
| **Redis** | `localhost:6379` | - | - | - |
| **Grafana** | `http://localhost:3001`| `admin` | `admin` | - |
| **Prometheus** | `http://localhost:9090`| - | - | - |
| **Mailpit** (e-mails do sistema) | `http://localhost:8025` | - | - | - |
| **Kibana** (logs, com `--profile logs`) | `http://localhost:5601` | - | - | - |
| **gRPC do auth-service** (interno) | `auth-service:9091` | - | - | - |

> **Portas:** o site usa a `3000` e o Grafana a `3001`. A `8080` é do API Gateway. `patient`, `record` e `triage` não publicam porta no computador, para poderem ter várias réplicas.

> **Swagger:** abra `http://localhost:8081/swagger-ui.html`, execute o `POST /api/v1/auth/login`, copie o `token` e cole no botão **Authorize**. O mesmo token funciona no Swagger dos outros serviços com porta publicada (8085 e 8086).

> **Segredo do JWT:** o valor padrão serve só para desenvolvimento. Para trocar, crie um arquivo `.env` na raiz com `JWT_SECRET=<no mínimo 32 caracteres>`; o docker-compose repassa o mesmo valor a todos os serviços. Os containers Java usam o fuso `America/Sao_Paulo`, para que as datas e horas fiquem no horário de Brasília.

> *Dica: Utilizaremos ferramentas como **DBeaver** ou **MongoDB Compass** para visualizar os dados.*

### 4. Parar e Limpar os Serviços
Para pausar os containers temporariamente sem perder os dados:
```bash
docker compose down
```

**⚠️ Reset Completo:** Para recriar os bancos do zero (apagando todos os dados), utilizaremos a flag `-v`. Mudança de esquema **não** exige reset: crie uma migração nova (`V3__...sql`) e o Flyway a aplica na próxima inicialização. Nunca edite uma migração que já rodou.
```bash
docker compose down -v
```
No próximo `docker compose up -d`, os bancos serão recriados novinhos em folha.

---

## 🔌 API REST

Todas as rotas são acessadas pelo gateway (`http://localhost:8080`) ou pelo frontend (`http://localhost:3000`, repassado pelo nginx). Exceto o login, todas exigem o header `Authorization: Bearer <token>`.

Erros seguem o formato padrão RFC 7807 (*Problem Details*). Erros de validação trazem o campo `erros` com a mensagem de cada campo. `401` = token ausente/inválido/expirado; `403` = perfil sem permissão; `503` = serviço fora do ar (resposta do circuit breaker ou da proteção entre serviços).

### 🔐 Autenticação (`auth-service`)

| Método | Rota | Acesso | Descrição | Sucesso | Erros |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/login` | Público | Troca e-mail e senha por um token JWT | `200` | `400`, `401` credenciais inválidas |
| `GET` | `/api/v1/auth/me` | Autenticado | Dados do usuário dono do token | `200` | `401` |
| `POST` | `/api/v1/auth/esqueci-senha` | Público | Envia por e-mail um link para criar nova senha. Corpo: `{ "email" }` | `202` (sempre, exista ou não o e-mail) | `400` |
| `POST` | `/api/v1/auth/redefinir-senha` | Público | Cria a nova senha. Corpo: `{ "token", "novaSenha" }` | `204` | `400` link inválido, usado ou expirado |
| `POST` | `/api/v1/auth/verificar-email` | Público | Confirma o e-mail da conta. Corpo: `{ "token" }` | `204` | `400` |
| `POST` | `/api/v1/auth/reenviar-verificacao` | Público | Reenvia o link de confirmação. Corpo: `{ "email" }` | `202` (sempre) | `400` |

**Confirmação de e-mail e recuperação de senha:**

- Toda conta criada pelo ADMIN recebe um e-mail com link de confirmação (válido por 24 h). Até confirmar, o login responde `403` com `"codigo": "EMAIL_NAO_VERIFICADO"`, e a tela oferece o reenvio. O administrador padrão já nasce confirmado.
- "Esqueci minha senha" envia um link de uso único, válido por 30 minutos. Pedir de novo invalida o link anterior.
- Os links levam um token aleatório de 256 bits; o banco guarda só o hash SHA-256 (tabela `tokens_usuario`).
- No ambiente de desenvolvimento os e-mails não saem da máquina: abra o **Mailpit** em http://localhost:8025 e clique no link.
- Para desligar a exigência (ex.: testes), suba o auth-service com `EXIGIR_EMAIL_VERIFICADO=false`.

```json
// POST /api/v1/auth/login
{ "email": "admin@healthsys.com", "senha": "admin123" }

// resposta
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tipo": "Bearer",
  "expiraEm": "2026-11-05T02:00:00Z",
  "usuario": { "id": 1, "nome": "Administrador", "email": "admin@healthsys.com", "perfil": "ADMIN", "criadoEm": "..." }
}
```

### 👤 Usuários (`auth-service`, somente ADMIN)

| Método | Rota | Descrição | Sucesso | Erros |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/usuarios` | Cadastra um usuário | `201` + header `Location` | `400` dados inválidos, `409` e-mail ou registro já cadastrado |
| `GET` | `/api/v1/usuarios` | Lista todos os usuários | `200` | - |
| `GET` | `/api/v1/usuarios/{id}` | Busca um usuário | `200` | `404` |
| `PUT` | `/api/v1/usuarios/{id}` | Atualiza (senha opcional; nula mantém a atual) | `200` | `400`, `404`, `409` |
| `PUT` | `/api/v1/usuarios/{id}/ativo` | Desativa ou reativa. Corpo: `{ "ativo": false }` | `200` | `404`, `409` ao tentar desativar a si mesmo |
| `DELETE` | `/api/v1/usuarios/{id}` | Remove um usuário | `204` | `404`, `409` ao tentar excluir a si mesmo |

```json
{ "nome": "Dra. Ana Souza", "email": "ana@hospital.com", "senha": "senhaForte123", "perfil": "MEDICO",
  "registroProfissional": "12345", "ufRegistro": "CE", "especialidade": "Cardiologia", "telefone": "(85) 98888-0000" }
```

- **Profissionais de saúde:** `MEDICO` exige CRM, UF e especialidade; `ENFERMEIRO` exige COREN e UF (especialidade opcional); os outros perfis ignoram esses campos. O mesmo número não se repete no mesmo conselho e estado.
- Conta desativada não faz login (`403` com `"codigo": "CONTA_DESATIVADA"`) e some da lista de profissionais. Um token já emitido continua válido até expirar (8 h), porque os serviços o conferem localmente.

- `perfil` aceita `ADMIN`, `RECEPCIONISTA`, `MEDICO` ou `ENFERMEIRO`.
- E-mails são normalizados para minúsculas e devem ser únicos.
- A resposta traz `emailVerificado`. Trocar o e-mail de um usuário exige confirmar o novo endereço.
- Senhas têm de 8 a 72 caracteres e são gravadas apenas como hash **BCrypt**; nenhuma resposta da API devolve a senha.

### 🧑‍⚕️ Profissionais (`auth-service`, qualquer perfil logado)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/profissionais?perfil=MEDICO&especialidade=Cardiologia` | Médicos e enfermeiros ativos: `id`, `nome`, `perfil`, `registro`, `especialidade` (sem e-mail e telefone) |
| `GET` | `/api/v1/profissionais/{id}` | Um profissional ativo (usado pela agenda para conferir o médico) |

### 📅 Agenda de consultas (`triage-service`)

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/agenda/consultas` | RECEPCIONISTA | Marca. Corpo: `{ "pacienteId", "medicoId", "sala": "CONS-01", "inicio": "2026-12-01T14:00", "duracaoMinutos": 30 }` |
| `GET` | `/api/v1/agenda/consultas?inicio=&fim=&medicoId=` | RECEPCIONISTA, MEDICO | Calendário (o médico vê só as suas) |
| `PUT` | `/api/v1/agenda/consultas/checkin` | RECEPCIONISTA | Presença do paciente. Corpo: `{ "codigo" }` |
| `PUT` | `/api/v1/agenda/consultas/{id}/cancelar` | RECEPCIONISTA | Corpo: `{ "motivo", "versao" }` |
| `PUT` | `/api/v1/agenda/consultas/{id}/concluir` | MEDICO | Só a própria, depois do check-in. Corpo: `{ "versao" }` |
| `GET` | `/api/v1/agenda/relatorios/comparecimento?inicio=2026-11-01&fim=2026-11-30` | ADMIN, MEDICO | Por médico: agendadas, presentes, faltas, canceladas e % de absenteísmo (também `.csv`) |

**Regras:**

- Médico, sala e paciente não podem estar em dois lugares ao mesmo tempo: `409` com o motivo. A garantia é do banco, com três *exclusion constraints* do PostgreSQL (`V2__agenda.sql`), então vale mesmo para duas marcações simultâneas.
- Não se marca no passado (`400`). Duração padrão de 30 minutos.
- Check-in de 60 minutos antes até 15 minutos depois do horário. Passada a tolerância, um job (a cada minuto) marca `FALTOU` e libera o horário.
- Avisos: o médico recebe "consulta agendada" e "paciente chegou"; a recepção recebe "paciente faltou".
- O comprovante tem um QR com o código de check-in; o campo da recepção aceita digitação ou leitor de QR USB.
- Presença, na ficha da disciplina, é o check-in do paciente. Escala de plantão e cadastro de consultórios ficaram como próximo passo (a sala é texto livre).

### 🩺 Pacientes (`patient-service`)

| Método | Rota | Acesso | Descrição | Sucesso | Erros |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/pacientes` | RECEPCIONISTA | Cadastra um paciente | `201` + header `Location` | `400`, `409` CPF já cadastrado |
| `GET` | `/api/v1/pacientes?busca=&page=0&size=20&sort=nome,asc` | Todos os perfis | Uma página da lista; `busca` filtra por trecho do nome ou pelo CPF **completo** | `200` | - |
| `GET` | `/api/v1/pacientes/{id}` | Todos os perfis | Busca um paciente | `200` | `404` |
| `PUT` | `/api/v1/pacientes/{id}` | RECEPCIONISTA | Atualiza um paciente | `200` | `400`, `404`, `409` |
| `DELETE` | `/api/v1/pacientes/{id}` | ADMIN | Remove um cadastro sem registros clínicos | `204` | `403`, `404`, `409` paciente com prontuário ou laudo |

A lista é paginada (a primeira página é a `0`):

```json
{ "conteudo": [ { "id": 1, "nome": "Maria da Silva" } ], "pagina": 0, "tamanho": 20, "totalElementos": 10000, "totalPaginas": 500 }
```

`size` vai até 100. `sort` aceita `nome`, `id`, `dataNascimento` e `criadoEm`, com `asc` ou `desc`. A busca usa um índice de trigramas (`pg_trgm`), que continua rápido com muitos cadastros.

```json
{
  "nome": "Maria da Silva",
  "cpf": "529.982.247-25",
  "dataNascimento": "1990-05-15",
  "sexo": "F",
  "telefone": "(85) 98888-0001",
  "email": "maria@email.com",
  "endereco": "Rua das Flores, 100 - Fortaleza/CE"
}
```

- Obrigatórios: `nome`, `cpf`, `dataNascimento` (formato `AAAA-MM-DD`, não pode estar no futuro) e `sexo` (`M`, `F` ou `O`).
- O CPF é aceito com ou sem pontuação, tem os dígitos verificadores conferidos e deve ser único. No banco ele fica **cifrado** (ver [Proteção de dados (LGPD)](#-proteção-de-dados-lgpd)), por isso a busca por CPF precisa dos 11 dígitos.
- A resposta inclui a `idade`, calculada a partir da data de nascimento, e a `versao` do registro.
- `GET /api/v1/pacientes/{id}` usa **cache distribuído no Redis** (10 minutos, descartado ao editar). Os outros serviços consultam o paciente a cada registro, então o cache tira carga do banco. Se o Redis cair, a leitura vai direto ao PostgreSQL.
- No `PUT`, envie de volta a `versao` recebida. Se outra pessoa salvou o paciente antes, a API responde `409` e nada é gravado (RN54).

### 📎 Foto, anexos e exportação

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/pacientes/{id}/anexos` | RECEPCIONISTA, MEDICO, ENFERMEIRO | `multipart/form-data` com `arquivo` e `categoria` (`FOTO`, `DOCUMENTO`, `LAUDO` ou `TERMO_CONSENTIMENTO`) |
| `GET` | `/api/v1/pacientes/{id}/anexos` | RECEPCIONISTA, MEDICO, ENFERMEIRO | Lista os anexos que o perfil pode ver |
| `GET` | `/api/v1/pacientes/{id}/anexos/{anexoId}/conteudo` | RECEPCIONISTA, MEDICO, ENFERMEIRO | Baixa o arquivo |
| `GET` | `/api/v1/pacientes/{id}/foto` | RECEPCIONISTA, MEDICO, ENFERMEIRO | A foto mais recente (`404` se não houver) |
| `GET` | `/api/v1/pacientes/exportar.csv?busca=` | Todos os perfis | Todos os pacientes da busca, em CSV para Excel (UTF-8, `;`, CPF mascarado) |
| `GET` | `/api/v1/pacientes/{id}/ficha.pdf` | Todos os perfis | Dados cadastrais; para MEDICO e ENFERMEIRO inclui alergias, vacinas e atendimentos |
| `GET` | `/api/v1/prontuarios/{pacienteId}/prontuario.pdf` | MEDICO, ENFERMEIRO | Consultas, exames e medicamentos (`record-service`) |

- Anexos: até **5 MB**, só PDF, PNG ou JPEG, conferidos pelo **conteúdo** do arquivo (não pela extensão). A foto precisa ser imagem.
- **Laudo** é dado clínico: só médico e enfermeiro enviam, listam e baixam.
- O arquivo é gravado no volume Docker `patient-arquivos` com um nome gerado pelo servidor; o banco guarda nome original, tipo, tamanho, SHA-256 e quem enviou.
- Todo PDF tem no rodapé quem gerou, quando, e o aviso de dados pessoais sensíveis (LGPD).

### 🔏 Proteção de dados (LGPD)

**CPF cifrado no banco.** O `patient-service` grava o CPF com **AES-256-GCM** (coluna `cpf_cifrado`, IV aleatório a cada gravação) e um **índice HMAC-SHA256** (coluna `cpf_indice`, `UNIQUE`). O índice permite buscar pelo CPF completo e impedir CPF repetido sem decifrar a tabela; quem copiar o banco ou um backup não lê o CPF de ninguém. A API continua devolvendo o CPF normal para quem tem acesso.

- As duas chaves saem do segredo `CPF_SEGREDO` (mínimo 32 caracteres; o docker-compose tem um valor de desenvolvimento). **Se ele mudar, os CPFs já gravados não podem mais ser lidos**: em produção, guarde-o num cofre de segredos.
- Bancos antigos são convertidos sozinhos pela migração `V6__cifrar_cpf` (Flyway em Java): cifra o CPF de quem já existe e apaga a coluna em texto puro.
- O script de carga (`seed-pacientes`) usa o mesmo esquema e o mesmo segredo.

**Registro de acessos.** Toda leitura de dados de um paciente fica registrada: quem (id, nome e perfil do token), quando, o quê, de qual IP e se foi **permitida ou bloqueada** (`403`). Cada serviço registra os acessos aos dados que ele mesmo guarda:

| Serviço | Onde fica | O que é registrado |
| :--- | :--- | :--- |
| `patient-service` | tabela `acessos` (PostgreSQL, migração `V7`) | Dados cadastrais (`GET /pacientes/{id}`), ficha clínica (histórico, alergias, vacinas, atendimentos), ficha em PDF, foto e documentos |
| `record-service` | coleção `acessos` (MongoDB) | Prontuário (consultas, exames, medicamentos) e prontuário em PDF |

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/pacientes/{id}/acessos` | ADMIN | Os 200 acessos mais recentes ao cadastro, à ficha clínica e aos documentos |
| `GET` | `/api/v1/prontuarios/{id}/acessos` | ADMIN | Os 200 acessos mais recentes ao prontuário |

Na tela: ficha do paciente → aba **Acessos** (só o administrador), com as duas listas juntas e o filtro "Só bloqueados". O registro é feito por um filtro dentro do Spring Security (`FiltroDeAuditoria`), depois da leitura do token e antes da checagem de perfil; por isso as tentativas bloqueadas também entram. A lista e a busca de pacientes não são registradas (não abrem um paciente específico).

### 📋 Ficha clínica (`patient-service`, só MEDICO e ENFERMEIRO)

| Método | Rota | Quem registra | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/pacientes/{id}/historico` | - | Atendimentos, vacinas e alergias juntos, do mais recente para o mais antigo (RF07) |
| `GET` / `POST` | `/api/v1/pacientes/{id}/alergias` | MEDICO e ENFERMEIRO | Alergias (RF08). Corpo: `{ "descricao": "Dipirona" }` |
| `GET` / `POST` | `/api/v1/pacientes/{id}/vacinas` | ENFERMEIRO | Vacinas aplicadas (RF09). Corpo: `{ "nomeVacina": "Hepatite B", "dataAplicacao": "2026-11-16", "dose": "1ª dose", "lote": "AB123" }` |
| `GET` / `POST` | `/api/v1/pacientes/{id}/atendimentos` | MEDICO e ENFERMEIRO | Atendimentos (RF06). Corpo: `{ "tipo": "CONSULTA", "data": "2026-11-16T09:30", "observacoes": "..." }` |

- `tipo` de atendimento: `CONSULTA`, `RETORNO`, `URGENCIA` ou `EMERGENCIA` (só o médico) e `ENFERMAGEM` (só o enfermeiro: curativo, medicação, orientação). Outro tipo para o perfil: `403`. Datas não podem estar no futuro.
- Cada registro guarda quem registrou (nome e perfil, lidos do token) e quando.
- Registros de prontuário não são editados nem apagados: uma correção é um novo registro. Por isso um paciente com registros clínicos não pode ser excluído.

### 🗂️ Prontuário (`record-service`, só MEDICO e ENFERMEIRO veem)

Guardado no MongoDB, nas coleções `consultas`, `exames` e `medicamentos` (cada documento tem o `pacienteId`).

| Método | Rota | Quem registra | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/prontuarios/{pacienteId}` | - | Consultas, exames e medicamentos do paciente de uma vez |
| `GET` / `POST` | `/api/v1/prontuarios/{pacienteId}/consultas` | MEDICO | Consultas (RF11). Corpo: `{ "data": "2026-11-16T09:30", "motivo": "Febre", "avaliacao": "...", "diagnostico": "...", "conduta": "..." }` |
| `GET` / `POST` | `/api/v1/prontuarios/{pacienteId}/exames` | MEDICO | Solicita exame (RF12). Corpo: `{ "nome": "Hemograma completo", "tipo": "LABORATORIAL", "observacoes": "..." }` |
| `PUT` | `/api/v1/prontuarios/{pacienteId}/exames/{exameId}/resultado` | MEDICO e ENFERMEIRO | Resultado (RF12). Corpo: `{ "resultado": "...", "dataResultado": "2026-11-16" }` |
| `GET` / `POST` | `/api/v1/prontuarios/{pacienteId}/medicamentos` | MEDICO | Prescrição (RF13). Corpo: `{ "nome": "Dipirona", "dosagem": "500 mg", "via": "ORAL", "frequencia": "de 6 em 6 horas", "dataInicio": "2026-11-16", "dataFim": "2026-11-20" }` |
| `PUT` | `/api/v1/prontuarios/{pacienteId}/medicamentos/{medicamentoId}/suspensao` | MEDICO | Suspende uma prescrição. Corpo: `{ "motivo": "..." }` |

- `tipo` de exame: `LABORATORIAL`, `IMAGEM` ou `OUTRO`. `via`: `ORAL`, `INTRAVENOSA`, `INTRAMUSCULAR`, `SUBCUTANEA`, `TOPICA`, `INALATORIA` ou `OUTRA`.
- Nada é apagado: o resultado de um exame é registrado uma única vez (`409` se já tiver) e um medicamento é suspenso com motivo, não excluído.
- Antes de gravar, o serviço confere no `patient-service` se o paciente existe (`404` se não existir, `503` se o serviço de pacientes estiver fora do ar). Essa chamada tem timeout, nova tentativa e circuit breaker.
- Cada registro gera um evento no tópico `prontuario.eventos` (exame solicitado, resultado registrado, medicamento prescrito/suspenso, consulta registrada).

### 🚑 Triagem (`triage-service`)

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/triagens` | RECEPCIONISTA, ENFERMEIRO | Coloca o paciente na fila. Corpo: `{ "pacienteId": 1, "queixaPrincipal": "Dor no peito há 1 hora", "modalidade": "PRESENCIAL" }` |
| `GET` | `/api/v1/triagens?status=&pacienteId=` | RECEPCIONISTA, ENFERMEIRO, MEDICO | Lista na ordem da fila (filtros opcionais) |
| `GET` | `/api/v1/triagens/{id}` | RECEPCIONISTA, ENFERMEIRO, MEDICO | Busca uma triagem |
| `PUT` | `/api/v1/triagens/{id}/avaliacao` | ENFERMEIRO | Sinais vitais e risco (RF14, RF15). Corpo: `{ "sintomas": "...", "pressaoArterial": "120/80", "temperatura": 37.8, "frequenciaCardiaca": 92, "saturacao": 97, "classificacaoRisco": "ALTO", "versao": 0 }` |
| `PUT` | `/api/v1/triagens/{id}/status` | conforme a regra abaixo | Muda o status. Corpo: `{ "status": "EM_ATENDIMENTO", "versao": 1 }` |

- **Teletriagem:** `modalidade` é `PRESENCIAL` (padrão) ou `REMOTA`. Na remota, o paciente está em casa ou numa unidade sem enfermeiro classificador, e a enfermagem o avalia por telefone ou vídeo. Os sinais vitais são opcionais (só o que o paciente mediu), a fila mostra a etiqueta "Teletriagem" e a enfermagem recebe o aviso "Nova teletriagem". O resto do fluxo (risco, chamada do médico, finalização) é o mesmo.
- Risco (RN38): `BAIXO`, `MEDIO`, `ALTO` ou `CRITICO`. Status (RN40): `PENDENTE`, `EM_ATENDIMENTO`, `FINALIZADA` ou `CANCELADA`.
- Caminhos permitidos: `PENDENTE → EM_ATENDIMENTO` (só MEDICO e só com risco classificado), `EM_ATENDIMENTO → FINALIZADA` (só MEDICO), `EM_ATENDIMENTO → PENDENTE` (devolver à fila) e `PENDENTE`/`EM_ATENDIMENTO → CANCELADA` (recepção, enfermagem ou médico). Triagem finalizada ou cancelada não muda mais (`409`).
- Um paciente só pode ter uma triagem ativa por vez (`409`).
- Ordem da fila: primeiro quem está em atendimento, depois quem ainda não foi classificado, depois do risco mais grave para o mais leve e, no empate, quem chegou antes.
- Como no cadastro de pacientes, envie a `versao` recebida: se outra pessoa mudou a triagem antes, a API responde `409` (RN54).
- A recepção vê a fila, mas a resposta não traz sintomas nem sinais vitais para esse perfil.
- Cada mudança gera um evento no tópico `triagem.eventos` (`TRIAGEM_ABERTA`, `TRIAGEM_AVALIADA`, `TRIAGEM_STATUS_ALTERADO`).

### 🔔 Notificações (`notification-service`, todos os perfis logados)

Cada pessoa recebe só o que é do seu perfil, ou o que foi enviado para ela (ex.: o resultado de um exame vai para o médico que pediu).

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/notificacoes` | As 50 mais recentes, com `lida` (true/false) |
| `GET` | `/api/v1/notificacoes/nao-lidas` | `{ "total": 3 }` |
| `PUT` | `/api/v1/notificacoes/{id}/lida` | Marca uma como lida |
| `PUT` | `/api/v1/notificacoes/lidas` | Marca todas como lidas |
| `WS` | `/api/v1/notificacoes/ws` | **Tempo real (WebSocket, RNF06)**: a tela abre a conexão e manda primeiro `{ "tipo": "autenticar", "token": "<JWT>" }`; depois recebe `{ "tipo": "notificacao" \| "mensagem", "dados": {...} }`. Token inválido: a conexão fecha com o código `4401` |
| `GET` | `/api/v1/notificacoes/stream` | Plano B do tempo real (Server-Sent Events), usado se o WebSocket for bloqueado |

| Evento | Quem é avisado | Gravidade |
| :--- | :--- | :--- |
| Novo paciente cadastrado | Recepção | Informação |
| Paciente entrou na triagem | Enfermagem | Informação |
| Risco crítico | Médico e enfermagem | **Crítico** (aviso fica na tela até ser fechado) |
| Risco alto / médio / baixo | Médico | Atenção / Informação |
| Paciente chamado, finalizado, cancelado ou devolvido à fila | Recepção (e enfermagem, quando faz sentido) | Informação |
| Exame solicitado, nova prescrição | Enfermagem | Informação |
| Resultado de exame | O médico que pediu | Atenção |
| Prescrição suspensa | Enfermagem | Atenção |
| Alerta de sinal vital do monitor | Médico e enfermagem | Atenção ou **Crítico** |
| Leito liberado (precisa de limpeza) / leito livre / paciente internado | Enfermagem / recepção | Informação |

### 💬 Mensagens entre profissionais (`notification-service`, RF17, só MEDICO e ENFERMEIRO)

Aba **Mensagens**: médicos e enfermeiros da mesma unidade conversam sobre os pacientes. A mensagem chega na hora (WebSocket), a aba mostra quantas não foram lidas e um aviso aparece em qualquer tela.

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/mensagens` | Envia. Corpo: `{ "destinatarioId": 8, "texto": "Pode avaliar o leito UTI-02?", "pacienteId": 15, "pacienteNome": "Maria Silva" }` (paciente opcional) |
| `GET` | `/api/v1/mensagens/conversas` | Caixa de entrada: uma linha por pessoa, com a última mensagem e as não lidas |
| `GET` | `/api/v1/mensagens/com/{usuarioId}` | Histórico da conversa com uma pessoa (as últimas 200, da mais antiga para a mais nova) |
| `PUT` | `/api/v1/mensagens/com/{usuarioId}/lidas` | Marca como lidas as mensagens recebidas dessa pessoa |
| `GET` | `/api/v1/mensagens/nao-lidas` | `{ "total": 3 }` |

- **RN42:** recepção e administrador recebem `403`.
- **RN43:** antes de gravar, o serviço pergunta ao `auth-service` **por gRPC** se o destinatário é um médico ou enfermeiro **ativo da mesma unidade** (`404` se não for). O nome e o perfil gravados vêm do token (quem envia) e do `auth-service` (quem recebe), nunca do corpo da requisição.
- `auth-service` fora do ar: `503` na hora (prazo de 5 s e circuit breaker `authGrpc`, visível no Grafana).

### 📴 Operação offline e sincronização (RF22, RNF25, RN52 a RN54)

Sem conexão, o sistema continua funcionando para as **operações definidas para o modo offline**:

| Operação | Quem | Conflito (RN54) |
| :--- | :--- | :--- |
| Abrir triagem | Recepção, enfermagem | Paciente já com triagem ativa: `409` na sincronização |
| Avaliar a triagem (sinais vitais e risco) | Enfermagem | Leva a `versao`: se alguém mudou antes, `409` |
| Cadastrar e atualizar paciente | Recepção | Leva a `versao`: se alguém salvou antes, `409` |
| Registrar alergia, vacina e atendimento | Médico, enfermagem | Não há (são registros novos) |

Como funciona (`frontend/src/offline.js`):

1. Sem conexão (ou com o servidor sem responder: 502/503/504), o registro vai para uma **fila guardada no navegador** e a tela avisa que ele está **pendente de sincronização**. Fechar a aba ou desligar o computador não perde nada.
2. As listas continuam aparecendo com os **últimos dados recebidos** (cache local), com o aviso de que podem estar desatualizadas. O site em si abre sem conexão graças a um *service worker* (`public/sw.js`).
3. Quando a conexão volta, a fila é **enviada sozinha**, na ordem em que foi feita (também a cada 15 s e pelo botão "Sincronizar agora"). A faixa no topo informa o resultado.
4. **RN54:** vale a primeira alteração salva no servidor. Uma alteração feita offline sobre uma versão antiga recebe `409` e **não sobrescreve nada**: vai para a lista "Registros feitos sem conexão que NÃO foram gravados", com a orientação de carregar a versão mais recente e refazer.

A fila e o cache são separados por usuário. Ao sair, o cache com dados de pacientes é apagado (LGPD); se ainda houver pendentes, o sistema pergunta antes.

**Para demonstrar:** no navegador, F12 → aba *Network* → *Offline*. Abra uma triagem e registre uma alergia; volte para *No throttling* e veja a faixa "Sincronização concluída". Para o conflito: edite o mesmo paciente offline numa janela e online em outra.

### 🛏️ Leitos e monitoramento (`monitoring-service`)

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/leitos` | Todos | Leitos com situação (o ADMIN não vê o nome do paciente) |
| `GET` | `/api/v1/leitos/ocupacao` | Todos | Painel de ocupação por setor (livres, ocupados, em limpeza, taxa %) |
| `POST` | `/api/v1/leitos` | ADMIN | Cadastra leito. Corpo: `{ "codigo": "ENF-07", "setor": "ENFERMARIA" }` |
| `DELETE` | `/api/v1/leitos/{id}` | ADMIN | Remove um leito livre |
| `PUT` | `/api/v1/leitos/{id}/ocupar` | MEDICO, ENFERMEIRO | Interna. Corpo: `{ "pacienteId": 1, "versao": 0 }` |
| `PUT` | `/api/v1/leitos/{id}/liberar` | MEDICO, ENFERMEIRO | Alta do leito (vai para higienização). Corpo: `{ "versao": 1 }` |
| `PUT` | `/api/v1/leitos/{id}/higienizado` | ENFERMEIRO | Limpeza feita, leito livre. Corpo: `{ "versao": 2 }` |
| `GET` | `/api/v1/monitoramento/leitos` | MEDICO, ENFERMEIRO | Leitos ocupados com a última leitura de sinais vitais, situação de cada sinal e "sem sinal" |
| `GET` | `/api/v1/monitoramento/alertas?ativos=true` | MEDICO, ENFERMEIRO | Alertas abertos (`ativos=false`: os últimos 100) |
| `PUT` | `/api/v1/monitoramento/alertas/{id}/reconhecer` | MEDICO, ENFERMEIRO | "Estou cuidando": encerra o alerta |

- Setores: `UTI`, `ENFERMARIA` e `EMERGENCIA`. Situação: `LIVRE` → `OCUPADO` → `HIGIENIZACAO` → `LIVRE`.
- Um leito só recebe paciente se estiver livre, e um paciente só ocupa um leito por vez (garantido também pelo banco).
- Na alta, os alertas abertos daquele paciente são encerrados.
- Cada mudança gera um evento no tópico `monitoramento.eventos`.


### Health checks
`GET /actuator/health` em cada serviço — público. `patient`, `record` e `triage` são consultados de dentro da rede do Docker:

```powershell
docker compose exec -T api-gateway wget -qO- http://triage-service:8084/actuator/health
```

---

## ☸️ Kubernetes, nuvem e escala (RNF08, RNF12 a RNF15, RNF24)

Manifestos completos em [`infra/k8s/`](infra/k8s/LEIA-ME.md): `kubectl apply -k infra/k8s`.

- **Health checks (RNF15):** cada serviço tem `startupProbe`, `readinessProbe` (`/actuator/health/readiness`) e `livenessProbe` (`/actuator/health/liveness`). Pod não pronto sai do balanceamento; pod travado é reiniciado.
- **Descoberta de serviços (RNF08):** o gateway usa o **Spring Cloud Kubernetes** com rotas `lb://<serviço>`: pergunta ao Kubernetes quais pods estão prontos e alterna entre eles. Nenhum endereço fixo.
- **Escala (RNF13) e alta disponibilidade (RNF14):** 2 réplicas dos serviços críticos, autoescala (HPA) até 5–6 pelo uso de CPU e `PodDisruptionBudget`. Como o JWT é validado em cada serviço, trocar de instância não pede login de novo.
- **Nuvem (RNF24):** ver [`docs/implantacao-nuvem.md`](docs/implantacao-nuvem.md) (EKS, AKS ou GKE; IaaS × PaaS).

## 🪵 Logs centralizados: ELK Stack (RNF19, RNF20)

```powershell
docker compose --profile logs up -d
```

- **Kibana:** http://localhost:5601 → *Discover* → **HealthSys - logs**. Filtre por `servico`, `nivel` (`ERROR`, `WARN`...) ou pela etiqueta `erro`.
- Caminho: stdout de cada container → **Filebeat** → **Logstash** (separa data, nível, serviço e classe do log do Spring) → **Elasticsearch**.
- O **Grafana** também tem a fonte *Logs (Elasticsearch)*: métricas, logs e saúde dos serviços no mesmo lugar (RNF20).
- Precisa de uns 2 GB a mais de memória no Docker Desktop.

## 🏋️ Testes de carga (RNF22)

```powershell
docker compose --profile carga run --rm k6                       # 50 usuários simultâneos
docker compose --profile carga run --rm -e CENARIO=estresse k6   # até 300, para achar o limite
```

Metas: 95% das respostas em menos de 2 s e menos de 1% de erros. Os resultados ficam em `testes-carga/resultados/`. Ver [`testes-carga/LEIA-ME.md`](testes-carga/LEIA-ME.md).

## 🔁 CI/CD (RNF21)

[`.github/workflows/ci.yml`](.github/workflows/ci.yml), no GitHub Actions:

1. A cada push e pull request: `mvn verify` nos 7 serviços (com os testes automatizados), `npm run build` do site e validação do `docker-compose.yml` e dos manifestos do Kubernetes.
2. Em pull request: confere se as mensagens de commit seguem o padrão `tipo(escopo): descrição` (ver [`CONTRIBUTING.md`](CONTRIBUTING.md)).
3. Na `main`: gera as 9 imagens Docker e publica no `ghcr.io`.
4. Manual ("Run workflow" → *Implantar no Kubernetes*): aplica os manifestos no cluster com as imagens daquela versão.

## 📌 Status do projeto

**Sprint 2 (semanas 3–4):** cadastro de usuários, cadastro de pacientes, autenticação JWT, API REST e primeira versão da interface web. ✅

**Sprint 3 (semanas 5–6): integração distribuída** ✅

| Item do cronograma | Situação |
| :--- | :--- |
| Implementação de API Gateway | ✅ Rotas para os 6 serviços, JWT na borda e circuit breaker por rota |
| Integração com mensageria (Kafka) | ✅ 4 tópicos de eventos, caixa de saída, DLT e consumidor idempotente |
| Implementação do serviço de triagem | ✅ Fila com classificação de risco e eventos |
| Notificações assíncronas | ✅ `notification-service` com aviso em tempo real (SSE) por perfil |
| Cache distribuído | ✅ Redis no `patient-service`, tolerante a falha |
| Monitoramento hospitalar (opcional do enunciado) | ✅ Leitos, ocupação, sinais vitais via MQTT (IoT simulado) e alertas |
| Monitoramento com Prometheus e Grafana | ✅ Adiantado das semanas 7–8: métricas, alertas e painel pronto |
| Testes de tolerância a falhas | ✅ Script com 7 cenários e testes automáticos de resiliência |

**Sprint 4 (semanas 7–8): produção e requisitos finais** ✅

| Item | Situação |
| :--- | :--- |
| Comunicação entre profissionais (RF17) | ✅ Mensagens em tempo real com histórico e paciente citado |
| Operação offline (RF22, RNF25) | ✅ Fila local, cache, sincronização automática e conflito RN54 |
| WebSocket (RNF06) | ✅ Canal único de notificações e mensagens (SSE como plano B) |
| gRPC (RNF04) | ✅ `notification-service` → `auth-service`, com token e circuit breaker |
| Deploy em Kubernetes (RNF08, RNF12–RNF15) | ✅ Manifestos, probes do Actuator, HPA e Spring Cloud Kubernetes |
| Logs centralizados (RNF19) | ✅ ELK Stack (Filebeat, Logstash, Elasticsearch, Kibana) |
| CI/CD (RNF21) | ✅ GitHub Actions: build, testes, padrão de commits, imagens e deploy |
| Testes de carga (RNF22) | ✅ k6 com três cenários e resultados registrados |
| Atendimento de enfermagem (ajuste de perfis) | ✅ Enfermeiro registra atendimentos de enfermagem |

**A fazer pela equipe:** rodar os testes de carga e anotar os números, gravar o vídeo e ensaiar o pitch (roteiro em [`docs/ficha-de-avaliacao.md`](docs/ficha-de-avaliacao.md)).
