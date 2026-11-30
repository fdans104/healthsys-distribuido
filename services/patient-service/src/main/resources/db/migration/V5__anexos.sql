-- V5 do patient-service: foto e anexos do paciente. O arquivo fica no disco (volume Docker);
-- o banco guarda a descrição dele.
CREATE TABLE IF NOT EXISTS anexos_paciente (
    id_anexo BIGSERIAL PRIMARY KEY,
    id_paciente INT NOT NULL REFERENCES pacientes(id_paciente) ON DELETE CASCADE,
    categoria VARCHAR(20) NOT NULL CHECK (categoria IN ('FOTO', 'DOCUMENTO', 'LAUDO', 'TERMO_CONSENTIMENTO')),
    nome_original VARCHAR(255) NOT NULL,
    tipo_conteudo VARCHAR(100) NOT NULL,
    tamanho_bytes BIGINT NOT NULL,
    caminho VARCHAR(255) NOT NULL, -- UUID gerado pelo servidor, nunca o nome enviado
    sha256 CHAR(64) NOT NULL,
    enviado_por_id INT,
    enviado_por_nome VARCHAR(150),
    enviado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_anexos_paciente ON anexos_paciente (id_paciente);
