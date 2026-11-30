# Como contribuir com o HealthSys

## Branches

- `main`: versão estável (é a que gera as imagens no CI/CD).
- Uma branch por pessoa ou por tarefa, ex.: `feat/mensagens-profissionais`, `fix/conflito-triagem`.
- Tudo entra na `main` por **pull request**, com o CI verde (build, testes e padrão de commits).

## Padrão das mensagens de commit (Conventional Commits)

```
tipo(escopo): descrição curta no imperativo
```

| Tipo | Quando usar | Exemplo |
| :--- | :--- | :--- |
| `feat` | Funcionalidade nova | `feat(mensagens): envio de mensagens entre profissionais (RF17)` |
| `fix` | Correção de erro | `fix(triagem): impede finalizar triagem sem risco (RN39)` |
| `docs` | Só documentação | `docs(readme): instruções do Kubernetes` |
| `test` | Só testes | `test(pacientes): conflito de edição (RN54)` |
| `refactor` | Mudança interna sem mudar o comportamento | `refactor(auth): separa o serviço de profissionais` |
| `perf` | Desempenho | `perf(pacientes): índice de trigramas na busca` |
| `build` / `ci` | Maven, Docker, GitHub Actions | `ci: publica as imagens no ghcr.io` |
| `chore` | Manutenção geral | `chore: remove arquivos de diagnóstico` |

Escopos usados: `gateway`, `auth`, `pacientes`, `prontuario`, `triagem`, `agenda`, `notificacoes`, `mensagens`,
`monitoramento`, `frontend`, `offline`, `k8s`, `infra`, `readme`.

O CI confere o padrão em todo pull request (job "Padrão das mensagens de commit").

## Código

- **Camadas:** `Controller` (HTTP) → `Service` (regras de negócio) → `Repository` (banco). Controller não acessa repositório.
- **DTOs:** a API recebe `...Request` (com Bean Validation: `@NotBlank`, `@Size`...) e devolve `...Response`;
  entidades do banco nunca saem na resposta.
- **Erros:** exceções de negócio tratadas no `GlobalExceptionHandler`, sempre no formato RFC 7807 (Problem Details).
- **Banco:** mudança de esquema = nova migração Flyway `V<n>__descricao.sql`. Nunca editar uma migração que já rodou.
- **Testes:** toda regra de negócio nova ganha teste unitário. Rodam no `mvn package` (e no build do Docker).
- **Nomes em português**, como o resto do projeto.
