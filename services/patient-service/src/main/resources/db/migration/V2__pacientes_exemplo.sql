-- V2 do patient-service (Flyway): carga inicial de exemplo para testes da equipe (CPFs válidos, fictícios).
-- Antes ficava em infra/db/postgres-patient-init/init.sql; agora o serviço é o único dono do seu banco.
INSERT INTO pacientes (nome, cpf, data_nascimento, sexo, telefone) VALUES
('Paciente Teste 1', '52998224725', '1990-05-15', 'M', '(85) 98888-0001'),
('Paciente Teste 2', '11144477735', '1985-11-20', 'F', '(85) 98888-0002')
ON CONFLICT DO NOTHING;
