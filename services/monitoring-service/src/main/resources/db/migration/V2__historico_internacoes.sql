-- V2 do monitoring-service: histórico de internações para o relatório de leitos (P0.7).
-- Sem chave estrangeira para o leito: o histórico continua mesmo que o leito seja removido.
CREATE TABLE IF NOT EXISTS internacoes (
    id_internacao BIGSERIAL PRIMARY KEY,
    id_leito INT NOT NULL,
    leito_codigo VARCHAR(20) NOT NULL,
    setor VARCHAR(20) NOT NULL,
    id_paciente INT NOT NULL,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP, -- nulo enquanto o paciente está internado
    CONSTRAINT ck_internacoes_periodo CHECK (fim IS NULL OR fim >= inicio)
);

-- No máximo uma internação aberta por leito.
CREATE UNIQUE INDEX IF NOT EXISTS uq_internacoes_aberta ON internacoes (id_leito) WHERE fim IS NULL;
CREATE INDEX IF NOT EXISTS idx_internacoes_periodo ON internacoes (inicio, fim);

-- Quem já está internado entra no histórico a partir de quando ocupou o leito.
INSERT INTO internacoes (id_leito, leito_codigo, setor, id_paciente, inicio)
SELECT id_leito, codigo, setor, id_paciente, COALESCE(ocupado_em, CURRENT_TIMESTAMP)
FROM leitos
WHERE status = 'OCUPADO'
  AND NOT EXISTS (SELECT 1 FROM internacoes i WHERE i.id_leito = leitos.id_leito AND i.fim IS NULL);
