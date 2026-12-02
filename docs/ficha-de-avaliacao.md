# Ficha de avaliação × HealthSys

A ficha que o professor enviou é a do projeto **DistriSchool** (escola). Ela vale como modelo para todas as equipes,
então cada item de escola foi "traduzido" para o hospital. Esta página mostra, item por item, **onde está no projeto**
e **como mostrar na apresentação**.

> Tradução usada: aluno → **paciente** · professor → **profissional de saúde** · turma/horário → **agenda de consultas e escala de plantão** · presença/chamada → **check-in do paciente e presença no plantão** · escola → **unidade de saúde**.

## 1. Funcionalidades implementadas (4,0)

| Critério da ficha (escola) | No hospital | Onde está | Como demonstrar |
| :--- | :--- | :--- | :--- |
| **Autenticação e autorização (0,5):** login, recuperação de senha, perfis, JWT, verificação de e-mail | Igual | `auth-service`; tela de login | Entrar com cada perfil; "Esqueci minha senha" e o link no Mailpit (http://localhost:8025); conta nova só entra depois de confirmar o e-mail |
| **Gestão de alunos (0,8):** CRUD, busca, upload, exportação PDF/CSV | **Pacientes** | `patient-service`; aba Pacientes | Cadastrar, buscar por nome/CPF (10.000 pacientes), enviar foto e documento, baixar CSV e ficha em PDF, prontuário em PDF |
| **Gestão de professores (0,5):** cadastro, atribuição, horários, relatórios | **Profissionais de saúde** | Usuários (CRM/COREN, especialidade), aba Escala | Cadastrar um médico com CRM; escalar no plantão; relatório de plantões (horas, atrasos, ausências) |
| **Turmas e horários (0,7):** criação, atribuições, conflitos, calendário | **Agenda de consultas e escala** | `triage-service` (agenda e plantões); abas Agenda e Escala | Marcar consulta no calendário; tentar marcar o mesmo médico/sala no mesmo horário → recusado (conflito) |
| **Presenças (0,5):** chamada, relatórios, notificações, QR code | **Check-in do paciente e presença no plantão** | Agenda (comprovante com QR) e "Meu plantão" | Imprimir o comprovante com QR, fazer o check-in, o médico recebe "paciente chegou"; relatório de comparecimento/absenteísmo |
| **Outras funcionalidades (1,0):** notificações, comunicação entre serviços, relatórios gerais | Triagem, prontuário, leitos, notificações, **mensagens entre profissionais** | Todas as abas | Triagem com risco crítico → aviso na hora; mensagem de médico para enfermeiro; aba Relatórios; leitos com sinais vitais ao vivo |

## 2. Requisitos não funcionais (2,0)

| Critério | Onde está | Como demonstrar |
| :--- | :--- | :--- |
| **Desempenho (0,5):** respostas < 2 s | Cache Redis, índice de busca, paginação; teste de carga k6 (`testes-carga/`) | Rodar `docker compose --profile carga run --rm k6` e mostrar o p95 abaixo de 2 s (Grafana: painel de tempo de resposta) |
| **Segurança (0,5):** criptografia, JWT, LGPD | BCrypt nas senhas, **CPF cifrado no banco (AES-256-GCM + índice HMAC)**, **registro de acessos** (quem abriu cada paciente, inclusive tentativas bloqueadas), JWT validado em cada serviço, perfis no servidor, CPF mascarado no CSV, rodapé LGPD nos PDFs, relatórios sem nome de paciente, cache apagado ao sair | Tentar abrir o prontuário como recepcionista (bloqueado) → entrar como ADMIN, ficha do paciente → aba **Acessos** mostra a tentativa bloqueada; no DBeaver, `SELECT cpf_cifrado FROM pacientes` (ilegível); senha com hash no banco |
| **Escalabilidade (0,5):** várias escolas, milhares de alunos | **Multiunidade** (Hospital Central, UPA Norte), 10.000 pacientes, réplicas e autoescala | Usuário da UPA não vê a fila do Hospital Central; `--scale patient-service=3`; HPA no Kubernetes |
| **UX (0,5):** interface responsiva, usabilidade | React; menu por perfil; avisos na hora; tela adaptada a celular | Abrir no celular ou diminuir a janela; mostrar a faixa de "sem conexão" |

## 3. Arquitetura (2,0)

| Critério da ficha | Onde está |
| :--- | :--- |
| **Microsserviços (0,5)** | 7 serviços Spring Boot, cada um com seu banco; API Gateway; REST + **gRPC** entre serviços |
| **Kafka (0,5):** produção e consumo de eventos (ex.: `student.created`) | `paciente.eventos` (`PACIENTE_CRIADO` = o `student.created` do hospital), `triagem.eventos`, `prontuario.eventos`, `monitoramento.eventos`; Kafka UI em http://localhost:8090 |
| **PostgreSQL + Flyway (0,5)** | 4 bancos PostgreSQL com migrações `V1__...sql` em cada serviço; tabela `flyway_schema_history` |
| **Docker (0,5):** containers de backend, frontend, Kafka e banco | `docker compose up -d --build` sobe tudo; também há Kubernetes em `infra/k8s` |

## 4. Qualidade do código (1,0)

| Critério | Onde está |
| :--- | :--- |
| **Organização e clareza (0,5)** | Pacotes por assunto (`paciente`, `clinico`, `triagem`...), nomes em português, README completo |
| **Boas práticas (0,5):** camadas, DTOs, validações, **padronização de commits** | Controller → Service → Repository; `...Request`/`...Response`; Bean Validation; erros RFC 7807; testes unitários; padrão de commits em [`CONTRIBUTING.md`](../CONTRIBUTING.md), conferido pelo CI |

> **Atenção, equipe:** daqui para frente, usem o padrão `tipo(escopo): descrição` em **todos** os commits
> (ex.: `feat(mensagens): envio de mensagens entre profissionais`). O histórico antigo não muda, mas o professor vê os novos.

## 5. Pitch (1,0)

| Critério | Peso | Dica |
| :--- | :--- | :--- |
| Clareza | 0,3 | Cada pessoa fala de uma parte; frases curtas; sem ler o slide |
| Demonstração | 0,4 | Mostrar **um fluxo completo**, não telas soltas (roteiro abaixo) |
| Tempo e organização | 0,3 | Ensaiar com cronômetro; deixar o sistema já ligado e logado antes |

### Roteiro sugerido (ajuste ao tempo que o professor der)

1. **Problema** (30 s): hospital com fila, informação espalhada, sistema que não pode parar.
2. **Solução e arquitetura** (1 min): um slide com o diagrama; 7 microsserviços, Kafka, gateway, um banco por serviço.
3. **Demonstração do fluxo completo** (3 min), com quatro janelas já logadas:
   1. *Recepção* cadastra o paciente e abre a triagem.
   2. *Enfermagem* recebe o aviso na hora, avalia e classifica como **crítico**.
   3. *Médico* recebe o alerta crítico, chama o paciente, manda **mensagem** para a enfermagem pedindo um exame.
   4. *Enfermagem* responde a mensagem; o médico prescreve; o paciente é internado e o monitor do leito mostra os sinais.
   5. **Offline:** F12 → Network → Offline, registra uma alergia, volta a conexão → "Sincronização concluída".
   6. **Tolerância a falhas:** `docker compose stop record-service` → o resto continua; o prontuário volta ao religar.
4. **Bastidores** (1 min): Kafka UI com os eventos, Grafana com métricas, Kibana com os logs, resultado do teste de carga.
5. **Fechamento** (20 s): o que foi feito e o que ficaria para uma versão real (HTTPS, homologação, LGPD completa).

## Requisitos do documento da equipe

Todos os RF01–RF22 e RNF01–RNF26 do documento "Definição dos requisitos do sistema" estão no projeto. Os que entraram
na última etapa: **RF17** (mensagens), **RF22/RNF25** (offline), **RNF04** (gRPC), **RNF06** (WebSocket),
**RNF08** (Spring Cloud Kubernetes), **RNF12–RNF15** (Kubernetes), **RNF19** (ELK), **RNF21** (CI/CD), **RNF22** (carga)
e **RNF24** (nuvem). Dos opcionais, estão feitos o **RO02** (QR code no comprovante) e o **RO03** (painel de leitos).
