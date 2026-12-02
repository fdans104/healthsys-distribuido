# Demonstração: preparar o cenário

O script [`preparar_cenario.py`](preparar_cenario.py) deixa o sistema pronto para a apresentação, sempre igual,
usando só a API (pelo gateway) e o Mailpit. Pode rodar antes de cada ensaio.

```bash
docker compose up -d
docker compose run --rm --build seed-pacientes   # uma vez: 10.000 pacientes para a busca
python demonstracao/preparar_cenario.py          # ou: --horario 14:30 para o horário da consulta
```

Precisa de Python 3.9 ou mais novo (só a biblioteca padrão).

## O que ele prepara

| Item | Situação depois do script |
| :--- | :--- |
| Usuários | Ana (recepção), Bruna (enfermagem), Dr. Carlos (médico, CRM) e Diego (enfermagem da **UPA Norte**), com e-mail já confirmado. Senha de todos: `Demo@2026` (`--senha` muda) |
| Paciente do fluxo | Uma paciente **nova a cada execução** (Joana Lima; se já existir, Marta Rocha, Lúcia Alves...), com alergia a dipirona |
| Fila de triagem | Só Pedro (risco baixo) e Rita (risco médio). Triagens de ensaios anteriores são canceladas (`--manter-fila` não cancela) |
| Leitos | UTI-01 ocupada pelo Antônio (monitor com sinais ao vivo); UTI-02 livre para a internação ao vivo; simulador com sinais normais |
| Escala | Plantão do Dr. Carlos e da Bruna começando agora, com entrada registrada (não geram aviso de ausência) |
| Agenda | Consulta da paciente do fluxo com o Dr. Carlos daqui a 30 minutos (ou no `--horario`), para o check-in ao vivo |

No fim, o script mostra os logins de cada janela, o nome e o CPF da paciente, o horário da consulta e os
comandos de terminal da apresentação.

## Cuidados

- O **check-in** só é aceito de 60 minutos antes até 15 minutos depois do horário da consulta. Rode o script
  pouco antes da apresentação, ou use `--horario`.
- Se o administrador tiver outra senha: `--admin-senha <senha>`.
- Se o Mailpit não estiver no ar, os e-mails dos usuários novos precisam ser confirmados pela tela.
