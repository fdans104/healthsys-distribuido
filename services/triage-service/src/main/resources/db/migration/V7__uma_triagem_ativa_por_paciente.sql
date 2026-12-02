-- Um paciente só pode ter UMA triagem em andamento por unidade (PENDENTE ou EM_ATENDIMENTO).
-- O serviço já conferia isso, mas dois pedidos ao mesmo tempo (clique duplo, sincronização offline junto com
-- a tela online, duas réplicas) passavam juntos pela conferência. Agora o próprio banco garante.

-- 1. Se já houver duplicadas (de antes desta versão), fica a mais recente e as mais antigas são canceladas.
--    Sem isso, o índice abaixo não poderia ser criado.
UPDATE triagens t
SET status = 'CANCELADA',
    atualizada_em = now(),
    atualizada_por_nome = 'Sistema (triagem duplicada)',
    versao = versao + 1
WHERE t.status IN ('PENDENTE', 'EM_ATENDIMENTO')
  AND EXISTS (SELECT 1
              FROM triagens mais_nova
              WHERE mais_nova.id_unidade = t.id_unidade
                AND mais_nova.id_paciente = t.id_paciente
                AND mais_nova.status IN ('PENDENTE', 'EM_ATENDIMENTO')
                AND mais_nova.id_triagem > t.id_triagem);

-- 2. Índice único PARCIAL: vale só para as triagens em andamento. Finalizadas e canceladas não entram,
--    então o paciente pode voltar ao pronto-atendimento quantas vezes precisar.
CREATE UNIQUE INDEX IF NOT EXISTS ux_triagens_uma_ativa_por_paciente
    ON triagens (id_unidade, id_paciente)
    WHERE status IN ('PENDENTE', 'EM_ATENDIMENTO');
