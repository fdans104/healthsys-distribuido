-- V2 do triage-service: agenda de consultas (o serviço passa a cuidar do "atendimento").
-- btree_gist permite misturar igualdade (médico, sala, paciente) com sobreposição de horários na mesma constraint.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE IF NOT EXISTS agendamentos (
    id_agendamento SERIAL PRIMARY KEY,
    -- Paciente e médico moram em outros serviços (RNF09): guarda-se o id e uma cópia do nome.
    id_paciente INT NOT NULL,
    paciente_nome VARCHAR(150) NOT NULL,
    id_medico INT NOT NULL,
    medico_nome VARCHAR(150) NOT NULL,
    especialidade VARCHAR(80),
    sala VARCHAR(20) NOT NULL,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'AGENDADO',
    codigo_checkin CHAR(8) NOT NULL UNIQUE, -- vai no QR do comprovante
    checkin_em TIMESTAMP,
    motivo_cancelamento VARCHAR(255),
    criado_por_nome VARCHAR(150),
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_por_nome VARCHAR(150),
    atualizado_em TIMESTAMP,
    versao BIGINT NOT NULL DEFAULT 0, -- RN54: número de edição do registro
    CONSTRAINT ck_agendamentos_status
        CHECK (status IN ('AGENDADO', 'PRESENTE', 'CONCLUIDO', 'FALTOU', 'CANCELADO')),
    CONSTRAINT ck_agendamentos_horario CHECK (fim > inicio),

    -- Conflitos garantidos pelo BANCO, mesmo com duas recepcionistas clicando ao mesmo tempo.
    -- tsrange(inicio, fim) é fechado no início e aberto no fim: 14:00-14:30 e 14:30-15:00 não colidem.
    -- Consulta cancelada ou com falta libera o horário.
    CONSTRAINT ex_medico_ocupado EXCLUDE USING gist (id_medico WITH =, tsrange(inicio, fim) WITH &&)
        WHERE (status NOT IN ('CANCELADO', 'FALTOU')),
    CONSTRAINT ex_sala_ocupada EXCLUDE USING gist (sala WITH =, tsrange(inicio, fim) WITH &&)
        WHERE (status NOT IN ('CANCELADO', 'FALTOU')),
    CONSTRAINT ex_paciente_ocupado EXCLUDE USING gist (id_paciente WITH =, tsrange(inicio, fim) WITH &&)
        WHERE (status NOT IN ('CANCELADO', 'FALTOU'))
);

CREATE INDEX IF NOT EXISTS idx_agendamentos_inicio ON agendamentos (inicio);
CREATE INDEX IF NOT EXISTS idx_agendamentos_medico ON agendamentos (id_medico, inicio);
