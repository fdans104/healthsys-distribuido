-- V5 do triage-service: escala de plantão (profissional x setor x horário) e presença da equipe.
-- btree_gist já foi criado na V2.
CREATE TABLE IF NOT EXISTS plantoes (
    id_plantao SERIAL PRIMARY KEY,
    id_unidade INT NOT NULL DEFAULT 1,
    -- O profissional mora no auth-service (RNF09): guarda-se o id e uma cópia do nome.
    id_profissional INT NOT NULL,
    profissional_nome VARCHAR(150) NOT NULL,
    perfil VARCHAR(20) NOT NULL,
    setor VARCHAR(20) NOT NULL,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    status VARCHAR(15) NOT NULL DEFAULT 'PREVISTO',
    entrada_em TIMESTAMP,
    saida_em TIMESTAMP,
    criado_por_nome VARCHAR(150),
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    versao BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_plantoes_perfil CHECK (perfil IN ('MEDICO', 'ENFERMEIRO')),
    CONSTRAINT ck_plantoes_setor CHECK (setor IN ('UTI', 'ENFERMARIA', 'EMERGENCIA', 'AMBULATORIO')),
    CONSTRAINT ck_plantoes_status CHECK (status IN ('PREVISTO', 'PRESENTE', 'CONCLUIDO', 'AUSENTE')),
    CONSTRAINT ck_plantoes_horario CHECK (fim > inicio),
    -- Ninguém está em dois plantões ao mesmo tempo, mesmo com duas pessoas escalando juntas.
    CONSTRAINT ex_plantao_sobreposto EXCLUDE USING gist (id_profissional WITH =, tsrange(inicio, fim) WITH &&)
);

CREATE INDEX IF NOT EXISTS idx_plantoes_unidade ON plantoes (id_unidade, inicio);
CREATE INDEX IF NOT EXISTS idx_plantoes_previstos ON plantoes (inicio) WHERE status = 'PREVISTO';
