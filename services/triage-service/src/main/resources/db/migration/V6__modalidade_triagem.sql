-- V6 do triage-service: teletriagem. A triagem pode ser presencial ou remota (telefone ou vídeo).
-- As triagens que já existiam foram todas presenciais.
ALTER TABLE triagens ADD COLUMN IF NOT EXISTS modalidade VARCHAR(10) NOT NULL DEFAULT 'PRESENCIAL';
ALTER TABLE triagens DROP CONSTRAINT IF EXISTS ck_triagens_modalidade;
ALTER TABLE triagens ADD CONSTRAINT ck_triagens_modalidade CHECK (modalidade IN ('PRESENCIAL', 'REMOTA'));
