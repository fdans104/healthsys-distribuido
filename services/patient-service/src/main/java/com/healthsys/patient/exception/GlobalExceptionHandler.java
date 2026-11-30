package com.healthsys.patient.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Erros no formato RFC 7807 (Problem Details), igual ao auth-service. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(RecursoNaoEncontradoException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(CpfJaCadastradoException.class)
    public ProblemDetail cpfDuplicado(CpfJaCadastradoException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setProperty("erros", Map.of("cpf", ex.getMessage()));
        return pd;
    }

    /**
     * RN54: edição feita sobre uma versão antiga do paciente. Vale tanto para a checagem do service
     * quanto para o caso de duas gravações simultâneas, em que o próprio banco recusa a segunda.
     */
    @ExceptionHandler({ConflitoEdicaoException.class, ObjectOptimisticLockingFailureException.class})
    public ProblemDetail conflitoDeEdicao(Exception ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ConflitoEdicaoException.MENSAGEM);
        pd.setProperty("erros", Map.of("versao", ConflitoEdicaoException.MENSAGEM));
        return pd;
    }

    /** Paciente com prontuário não pode ser excluído. */
    @ExceptionHandler(PacienteComRegistrosClinicosException.class)
    public ProblemDetail pacienteComRegistros(PacienteComRegistrosClinicosException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** Rede de segurança: dois cadastros simultâneos com o mesmo CPF batem no índice UNIQUE do banco. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail violacaoIntegridade(DataIntegrityViolationException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Dados conflitam com um registro existente");
    }

    @ExceptionHandler(PeriodoInvalidoException.class)
    public ProblemDetail periodoInvalido(PeriodoInvalidoException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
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

    /** JSON malformado, sexo fora de M/F/O ou data fora do formato AAAA-MM-DD. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail corpoInvalido(HttpMessageNotReadableException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Corpo da requisição inválido. Verifique o JSON, se o sexo é M, F ou O, se o tipo de atendimento é "
                        + "CONSULTA, RETORNO, URGENCIA ou EMERGENCIA e se as datas estão no formato AAAA-MM-DD.");
    }

    @ExceptionHandler(ArquivoInvalidoException.class)
    public ProblemDetail arquivoInvalido(ArquivoInvalidoException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setProperty("erros", Map.of("arquivo", ex.getMessage()));
        return pd;
    }

    @ExceptionHandler(AcaoNaoPermitidaException.class)
    public ProblemDetail naoPermitido(AcaoNaoPermitidaException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** Upload acima de spring.servlet.multipart.max-file-size. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail arquivoGrandeDemais(MaxUploadSizeExceededException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, "O arquivo passa do limite de 5 MB.");
    }

    @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class})
    public ProblemDetail envioIncompleto(Exception ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Envio incompleto: mande um formulário multipart com os campos 'arquivo' e 'categoria'.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Valor inválido para o parâmetro '" + ex.getName() + "'");
    }
}