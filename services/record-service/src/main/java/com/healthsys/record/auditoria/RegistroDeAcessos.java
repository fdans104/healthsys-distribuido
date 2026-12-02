package com.healthsys.record.auditoria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Registro de acessos ao prontuário (LGPD): quem abriu o prontuário de qual paciente, quando, e se foi permitido.
 * Tentativas bloqueadas (403) também entram: são justamente as que mais interessam numa auditoria.
 */
@Service
public class RegistroDeAcessos {

    private static final Logger log = LoggerFactory.getLogger(RegistroDeAcessos.class);
    static final int LIMITE_DA_CONSULTA = 200;

    private final AcessoRepository repository;

    public RegistroDeAcessos(AcessoRepository repository) {
        this.repository = repository;
    }

    /**
     * Se o MongoDB falhar aqui, o atendimento não para (a resposta ao usuário já foi decidida):
     * o problema fica no log, com a etiqueta "auditoria", para a equipe investigar.
     */
    public void registrar(RecursoAuditado.Acesso acesso, String caminho, Jwt jwt, int status, String ip) {
        try {
            Object unidade = jwt.getClaim("unidadeId");
            repository.save(new AcessoAoProntuario(
                    acesso.pacienteId(), acesso.recurso(), caminho, idDoUsuario(jwt),
                    jwt.getClaimAsString("nome"), jwt.getClaimAsString("perfil"),
                    unidade instanceof Number n ? n.intValue() : null,
                    status, ip, LocalDateTime.now()));
        } catch (RuntimeException e) {
            log.error("[auditoria] Não foi possível registrar o acesso de {} ao prontuário {}: {}",
                    jwt.getSubject(), acesso.pacienteId(), e.getMessage());
        }
    }

    public List<AcessoResponse> doPaciente(Integer pacienteId) {
        return repository.findByPacienteIdOrderByAcessadoEmDesc(pacienteId, PageRequest.of(0, LIMITE_DA_CONSULTA))
                .stream().map(AcessoResponse::de).toList();
    }

    private static Integer idDoUsuario(Jwt jwt) {
        try {
            return Integer.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException e) {
            return null;
        }
    }
}
