-- V4 do patient-service: índices para a lista paginada continuar rápida com milhares de pacientes.
-- Busca por trecho do nome: o Hibernate gera "upper(nome) like upper(?)"; o índice trigram atende esse LIKE.
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX IF NOT EXISTS idx_pacientes_nome_trgm ON pacientes USING gin (upper(nome) gin_trgm_ops);

-- Busca pelo início do CPF (LIKE '529982%'): precisa de índice próprio para prefixo.
CREATE INDEX IF NOT EXISTS idx_pacientes_cpf_prefixo ON pacientes (cpf varchar_pattern_ops);

-- Ordem padrão da lista (nome, com o id como desempate).
CREATE INDEX IF NOT EXISTS idx_pacientes_nome_id ON pacientes (nome, id_paciente);
