-- V3 do triage-service: dados para os relatórios (P0.7).
-- Quando o médico chamou o paciente pela primeira vez (fim da espera) e quem fez a avaliação.
ALTER TABLE triagens ADD COLUMN IF NOT EXISTS atendimento_iniciado_em TIMESTAMP;
ALTER TABLE triagens ADD COLUMN IF NOT EXISTS avaliada_por_id INT;

-- Quem já está em atendimento: a última atualização foi a chamada do médico.
-- Triagens já encerradas ficam sem o dado e não entram no tempo médio de espera.
UPDATE triagens SET atendimento_iniciado_em = atualizada_em
WHERE status = 'EM_ATENDIMENTO' AND atendimento_iniciado_em IS NULL;

CREATE INDEX IF NOT EXISTS idx_triagens_aberta_em ON triagens (aberta_em);
