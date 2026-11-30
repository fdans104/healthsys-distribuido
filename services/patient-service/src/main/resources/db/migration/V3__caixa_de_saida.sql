-- V3 do patient-service: caixa de saída (transactional outbox) do tópico "paciente.eventos".
-- O evento é gravado na mesma transação do cadastro e enviado depois ao Kafka: com o Kafka fora do ar,
-- a recepção continua trabalhando e nenhum evento se perde.
CREATE TABLE IF NOT EXISTS eventos_pendentes (
    id_evento BIGSERIAL PRIMARY KEY,
    evento_id VARCHAR(36) NOT NULL UNIQUE,
    topico VARCHAR(100) NOT NULL,
    chave VARCHAR(100),
    payload TEXT NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    enviado_em TIMESTAMPTZ,
    tentativas INT NOT NULL DEFAULT 0,
    ultimo_erro VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_eventos_nao_enviados ON eventos_pendentes (id_evento) WHERE enviado_em IS NULL;
