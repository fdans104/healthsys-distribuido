package com.healthsys.triage.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Erros no formato RFC 7807 (Problem Details), igual aos outros serviços. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(RecursoNaoEncontradoException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ProblemDetail regraNegocio(RegraNegocioException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AcaoNaoPermitidaException.class)
    public ProblemDetail naoPermitida(AcaoNaoPermitidaException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler({ConflitoEdicaoException.class, ObjectOptimisticLockingFailureException.class})
    public ProblemDetail conflitoDeEdicao(Exception ex) {
        String mensagem = ConflitoEdicaoException.MENSAGEM;
        if (ex instanceof ConflitoEdicaoException) {
            mensagem = ex.getMessage();
        } else if (String.valueOf(((ObjectOptimisticLockingFailureException) ex).getPersistentClassName())
                .endsWith("Agendamento")) {
            mensagem = ConflitoEdicaoException.MENSAGEM_CONSULTA;
        } else if (String.valueOf(((ObjectOptimisticLockingFailureException) ex).getPersistentClassName())
                .endsWith("Plantao")) {
            mensagem = "Este plantão acabou de ser alterado. Atualize a escala e tente novamente.";
        }
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, mensagem);
        pd.setProperty("erros", Map.of("versao", mensagem));
        return pd;
    }

    @ExceptionHandler(DadosInvalidosException.class)
    public ProblemDetail dadosInvalidos(DadosInvalidosException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setProperty("erros", Map.of(ex.getCampo(), ex.getMessage()));
        return pd;
    }

    /**
     * Rede de segurança da agenda: duas marcações simultâneas passam juntas pela conferência do serviço,
     * mas a constraint de exclusão do PostgreSQL (SQLState 23P01) só deixa uma entrar.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail violacaoNoBanco(DataIntegrityViolationException ex) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && "23P01".equals(sql.getSQLState())) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, horarioOcupado(sql.getMessage()));
            }
            // Índice único da migração V7: duas aberturas simultâneas da triagem do mesmo paciente.
            if (causa instanceof SQLException sql && "23505".equals(sql.getSQLState())
                    && String.valueOf(sql.getMessage()).contains("ux_triagens_uma_ativa_por_paciente")) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                        "Este paciente já tem uma triagem em andamento.");
            }
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Dados conflitam com um registro existente.");
    }

    /** Duas gravações disputando o mesmo horário também podem terminar em deadlock no banco. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ProblemDetail disputaNoBanco(PessimisticLockingFailureException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Outra pessoa estava gravando o mesmo horário. Atualize a agenda e tente novamente.");
    }

    private static String horarioOcupado(String mensagemDoBanco) {
        String detalhe = String.valueOf(mensagemDoBanco);
        if (detalhe.contains("ex_plantao_sobreposto")) {
            return "O profissional já está escalado nesse horário.";
        }
        if (detalhe.contains("ex_medico_ocupado")) {
            return "O médico já tem consulta nesse horário.";
        }
        if (detalhe.contains("ex_sala_ocupada")) {
            return "A sala já está ocupada nesse horário.";
        }
        if (detalhe.contains("ex_paciente_ocupado")) {
            return "O paciente já tem consulta nesse horário.";
        }
        return "Esse horário acabou de ser ocupado.";
    }

    @ExceptionHandler(ServicoIndisponivelException.class)
    public ProblemDetail indisponivel(ServicoIndisponivelException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validacao(MethodArgumentNotValidException ex) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> erros.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dados inválidos");
        pd.setProperty("erros", erros);
        return pd;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail corpoInvalido(HttpMessageNotReadableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Corpo da requisição inválido. A classificação de risco deve ser BAIXO, MEDIO, ALTO ou CRITICO, "
                        + "o status PENDENTE, EM_ATENDIMENTO, FINALIZADA ou CANCELADA, "
                        + "e datas no formato 2026-12-01T14:00.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Valor inválido para o parâmetro '" + ex.getName() + "'");
    }
}
