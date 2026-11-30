-- V4 do triage-service: multiunidade (P0.8). O que existia antes pertence à unidade 1.
-- As unidades são cadastradas no auth-service; aqui fica só o número (sem chave estrangeira entre bancos).
ALTER TABLE triagens ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1;
ALTER TABLE agendamentos ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1;

CREATE INDEX IF NOT EXISTS idx_triagens_unidade ON triagens (id_unidade, status);
CREATE INDEX IF NOT EXISTS idx_agendamentos_unidade ON agendamentos (id_unidade, inicio);

-- A "CONS-01" do hospital e a "CONS-01" da UPA são salas diferentes. Médico e paciente continuam sem poder
-- estar em dois lugares, seja qual for a unidade.
ALTER TABLE agendamentos DROP CONSTRAINT IF EXISTS ex_sala_ocupada;
ALTER TABLE agendamentos ADD CONSTRAINT ex_sala_ocupada
    EXCLUDE USING gist (id_unidade WITH =, sala WITH =, tsrange(inicio, fim) WITH &&)
    WHERE (status NOT IN ('CANCELADO', 'FALTOU'));
