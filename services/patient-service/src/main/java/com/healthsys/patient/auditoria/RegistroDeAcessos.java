package com.healthsys.patient.auditoria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Registro de acessos (LGPD): guarda quem abriu os dados de qual paciente, quando, e se o acesso foi permitido.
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
     * Grava numa transação própria. Se o banco falhar aqui, o atendimento não para (a resposta ao usuário
     * já foi decidida): o problema fica no log, com a etiqueta "auditoria", para a equipe investigar.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(RecursoAuditado.Acesso acesso, String caminho, Jwt jwt, int status, String ip) {
        try {
            Object unidade = jwt.getClaim("unidadeId");
            repository.save(new AcessoAoPaciente(
                    acesso.pacienteId(), acesso.recurso(), limitar(caminho, 200),
                    idDoUsuario(jwt), limitar(jwt.getClaimAsString("nome"), 150),
                    limitar(jwt.getClaimAsString("perfil"), 30),
                    unidade instanceof Number n ? n.intValue() : null,
                    status, limitar(ip, 45), LocalDateTime.now()));
        } catch (RuntimeException e) {
            log.error("[auditoria] Não foi possível registrar o acesso de {} ao paciente {}: {}",
                    jwt.getSubject(), acesso.pacienteId(), e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<AcessoResponse> doPaciente(Integer pacienteId) {
        return repository.findByPacienteIdOrderByAcessadoEmDescIdDesc(pacienteId, PageRequest.of(0, LIMITE_DA_CONSULTA))
                .stream().map(AcessoResponse::de).toList();
    }

    private static Integer idDoUsuario(Jwt jwt) {
        try {
            return Integer.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException e) {
            return null;
        }
    }

    private static String limitar(String valor, int tamanho) {
        return valor == null || valor.length() <= tamanho ? valor : valor.substring(0, tamanho);
    }
}
