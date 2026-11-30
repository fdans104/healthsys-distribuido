-- V2 do auth-service: confirmação de e-mail e recuperação de senha.

-- Conta só entra depois de confirmar o e-mail. Quem já existia antes desta versão é dado como confirmado.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS email_verificado BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE usuarios SET email_verificado = TRUE;

-- Tokens de uso único enviados por e-mail. Só o hash SHA-256 fica no banco: quem ler a tabela
-- não consegue usar o link. O token original existe apenas dentro do e-mail.
CREATE TABLE IF NOT EXISTS tokens_usuario (
    id_token BIGSERIAL PRIMARY KEY,
    id_usuario INT NOT NULL REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    tipo VARCHAR(30) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expira_em TIMESTAMP NOT NULL,
    usado_em TIMESTAMP,
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_tokens_tipo CHECK (tipo IN ('VERIFICACAO_EMAIL', 'RECUPERACAO_SENHA'))
);

CREATE INDEX IF NOT EXISTS idx_tokens_usuario ON tokens_usuario (id_usuario, tipo);
