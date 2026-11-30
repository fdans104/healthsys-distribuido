-- V7 do patient-service: registro de acessos (LGPD, art. 37: registro das operações de tratamento).
-- Uma linha a cada vez que alguém abre dados de um paciente: quem, quando, o quê e se foi permitido.
-- Sem chave estrangeira para pacientes: o registro continua existindo mesmo se o cadastro for excluído.
CREATE TABLE IF NOT EXISTS acessos (
    id_acesso BIGSERIAL PRIMARY KEY,
    id_paciente INT NOT NULL,
    recurso VARCHAR(30) NOT NULL,
    caminho VARCHAR(200) NOT NULL,
    usuario_id INT,
    usuario_nome VARCHAR(150),
    usuario_perfil VARCHAR(30),
    unidade_id INT,
    status_http INT NOT NULL,
    ip VARCHAR(45),
    acessado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- A consulta é sempre "acessos deste paciente, do mais recente para o mais antigo".
CREATE INDEX IF NOT EXISTS idx_acessos_paciente_data ON acessos (id_paciente, acessado_em DESC);
