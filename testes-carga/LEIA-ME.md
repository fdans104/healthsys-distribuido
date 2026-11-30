# Testes de carga (RNF22)

Script [`carga.js`](carga.js) para o [k6](https://k6.io/). Não precisa instalar nada: roda num container.

| Cenário | Usuários simultâneos | Para quê |
| :--- | :--- | :--- |
| `fumaca` | 1 por 30 s | Conferir se está tudo no ar antes do teste |
| `carga` (padrão) | sobe até 50, mantém 2 min | Uso normal de um plantão movimentado |
| `estresse` | 100 → 200 → 300 | Encontrar o ponto de sobrecarga |

Cada usuário virtual busca pacientes por nome, abre a ficha de um deles, consulta a ocupação dos leitos e o total de pacientes, e espera 1 a 2 s entre as ações.

**Metas** (ficha de avaliação, "Desempenho"): 95% das respostas em menos de 2 s (`p(95)<2000`) e menos de 1% de erros.

## Como rodar

```powershell
docker compose up -d --build                                    # sistema no ar
docker compose run --rm --build seed-pacientes                  # 10.000 pacientes (uma vez)
docker compose --profile carga run --rm -e CENARIO=fumaca k6
docker compose --profile carga run --rm k6                      # cenário "carga"
docker compose --profile carga run --rm -e CENARIO=estresse k6
```

Durante o teste, acompanhe no **Grafana** (http://localhost:3001): requisições por segundo, tempo de resposta (p95), erros 5xx e memória de cada serviço.

Para ver a escala horizontal ajudando, rode o cenário de estresse duas vezes e compare:

```powershell
docker compose up -d --scale patient-service=3
```

## Resultados

Cada execução grava em [`resultados/`](resultados/) um resumo `.txt` (tempo médio, p95, p99, erros e se cada meta passou) e o `.json` completo do k6. Anote na documentação final:

| Data | Cenário | Réplicas do patient-service | Req/s | p95 | Erros | Metas |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| | | | | | | |
