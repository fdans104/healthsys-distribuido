-- V3 do auth-service: o profissional de saúde é um usuário com dados de registro no conselho.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS registro_profissional VARCHAR(20); -- CRM (médico) ou COREN (enfermeiro)
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS uf_registro CHAR(2);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS especialidade VARCHAR(80);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS telefone VARCHAR(20);
-- Quem já atendeu não precisa ser excluído: a conta é desativada e deixa de entrar no sistema.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS ativo BOOLEAN NOT NULL DEFAULT TRUE;

-- O mesmo número pode existir em estados diferentes e em conselhos diferentes (CRM x COREN),
-- mas nunca duas vezes no mesmo conselho e estado.
CREATE UNIQUE INDEX IF NOT EXISTS uk_usuarios_registro
    ON usuarios (perfil, uf_registro, registro_profissional)
    WHERE registro_profissional IS NOT NULL;
