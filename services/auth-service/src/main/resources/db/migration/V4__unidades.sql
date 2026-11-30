-- V4 do auth-service: unidades da rede (hospital, UPA, UBS). Cada usuário trabalha em uma unidade, e o
-- token leva essa unidade para os outros serviços filtrarem triagem, leitos, agenda e avisos.
-- O paciente continua único na rede (como o Cartão SUS): não tem unidade.
CREATE TABLE IF NOT EXISTS unidades (
    id_unidade SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL UNIQUE,
    tipo VARCHAR(10) NOT NULL,
    cidade VARCHAR(80),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_unidades_tipo CHECK (tipo IN ('HOSPITAL', 'UPA', 'UBS'))
);

-- Duas unidades de exemplo. A 1 é a unidade padrão: tudo o que existia antes desta versão pertence a ela.
INSERT INTO unidades (nome, tipo, cidade) VALUES
    ('Hospital Central', 'HOSPITAL', 'Fortaleza'),
    ('UPA Norte', 'UPA', 'Fortaleza')
ON CONFLICT (nome) DO NOTHING;

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS id_unidade INT NOT NULL DEFAULT 1 REFERENCES unidades (id_unidade);
CREATE INDEX IF NOT EXISTS idx_usuarios_unidade ON usuarios (id_unidade);
