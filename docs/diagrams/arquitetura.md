# Arquitetura do HealthSys Distribuído

Visão geral dos serviços e de como eles conversam. As decisões e os motivos estão em [`docs/Arquitetura.pdf`](../Arquitetura.pdf).

```mermaid
flowchart TB
    Browser([Navegador]) -->|":3000"| Nginx[frontend<br/>nginx + React<br/>offline: service worker]
    Nginx -->|"REST /api/**"| GW[api-gateway :8080<br/>rotas · JWT · circuit breaker]

    subgraph Servicos [Microsserviços: cada um com o seu banco]
        Auth[auth-service :8081<br/>gRPC :9091]
        Pat[patient-service :8082]
        Rec[record-service :8083]
        Tri[triage-service :8084]
        Not[notification-service :8085]
        Mon[monitoring-service :8086]
    end

    GW --> Auth & Pat & Rec & Tri & Not & Mon

    %% Chamadas síncronas internas
    Rec -.->|"REST + retry + circuit breaker"| Pat
    Tri -.->|"REST + retry + circuit breaker"| Pat
    Mon -.->|"REST + retry + circuit breaker"| Pat
    Tri -.->|"REST: confere o médico"| Auth
    Not -.->|"gRPC: confere o destinatário"| Auth

    %% Eventos (caixa de saída -> Kafka)
    K{{Kafka<br/>3 partições, chave = id do paciente}}
    Pat ==>|"paciente.eventos"| K
    Tri ==>|"triagem.eventos"| K
    Rec ==>|"prontuario.eventos"| K
    Mon ==>|"monitoramento.eventos"| K
    K ==>|"todos os tópicos"| Not
    K ==>|"paciente.eventos (cópia do nome)"| Tri
    K ==>|"paciente.eventos (cópia do nome)"| Mon

    %% Tempo real
    Not -.->|"WebSocket (SSE como plano B)"| Browser

    %% IoT
    IoT[Monitores dos leitos<br/>simulador IoT] -->|MQTT| MQ{{Mosquitto}}
    MQ --> Mon

    %% Bancos
    Auth --> PGA[(PostgreSQL<br/>auth)]
    Pat --> PGP[(PostgreSQL<br/>pacientes)]
    Pat --> RD[(Redis<br/>cache)]
    Rec --> MG[(MongoDB<br/>prontuários)]
    Tri --> PGT[(PostgreSQL<br/>triagem)]
    Not --> MGN[(MongoDB<br/>notificações)]
    Mon --> PGM[(PostgreSQL<br/>monitoramento)]

    %% Observabilidade
    Servicos -.->|"/actuator/prometheus"| Prom[Prometheus] --> Graf[Grafana]
    Servicos -.->|"stdout -> Filebeat -> Logstash"| ES[(Elasticsearch)] --> Kib[Kibana]
```

## Resumo

| Tipo de comunicação | Onde |
| :--- | :--- |
| REST (síncrono) | Navegador → gateway → serviços; record, triage e monitoring → patient; triage → auth |
| gRPC (síncrono) | notification → auth |
| Kafka (assíncrono) | patient, triage, record e monitoring publicam; notification, triage e monitoring consomem |
| WebSocket / SSE | notification → navegador |
| MQTT | monitores → Mosquitto → monitoring |
