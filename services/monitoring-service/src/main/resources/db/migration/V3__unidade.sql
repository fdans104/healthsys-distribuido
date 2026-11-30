-- V3 do monitoring-service: multiunidade (P0.8). O que existia antes pertence à unidade 1.
ALTER TABLE leitos ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1;
ALTER TABLE alertas ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1;
ALTER TABLE internacoes ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1;

-- O código do leito se repete entre unidades (toda UPA tem a sua EMG-01), mas não dentro da mesma.
ALTER TABLE leitos DROP CONSTRAINT IF EXISTS leitos_codigo_key;
ALTER TABLE leitos DROP CONSTRAINT IF EXISTS uq_leitos_unidade_codigo;
ALTER TABLE leitos ADD CONSTRAINT uq_leitos_unidade_codigo UNIQUE (id_unidade, codigo);

DROP INDEX IF EXISTS idx_alertas_leito_tipo;
CREATE INDEX IF NOT EXISTS idx_alertas_unidade_leito_tipo ON alertas (id_unidade, leito_codigo, tipo, criado_em DESC);
CREATE INDEX IF NOT EXISTS idx_internacoes_unidade ON internacoes (id_unidade, inicio);

-- Leitos de exemplo da unidade 2 (UPA Norte): repetem códigos da unidade 1 de propósito.
INSERT INTO leitos (id_unidade, codigo, setor, status)
VALUES (2, 'EMG-01', 'EMERGENCIA', 'LIVRE'), (2, 'EMG-02', 'EMERGENCIA', 'LIVRE'), (2, 'ENF-01', 'ENFERMARIA', 'LIVRE')
ON CONFLICT (id_unidade, codigo) DO NOTHING;
