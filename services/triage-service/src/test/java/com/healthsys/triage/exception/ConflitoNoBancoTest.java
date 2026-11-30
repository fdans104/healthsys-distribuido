package com.healthsys.triage.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/** A rede de segurança da agenda: a recusa da constraint de exclusão vira 409 com mensagem legível. */
class ConflitoNoBancoTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private ProblemDetail tratar(String mensagem, String sqlState) {
        SQLException doBanco = new SQLException(mensagem, sqlState);
        return handler.violacaoNoBanco(new DataIntegrityViolationException("erro", new RuntimeException(doBanco)));
    }

    @Test
    void exclusao23P01ViraConflitoDeAgenda() {
        ProblemDetail pd = tratar("conflicting key value violates exclusion constraint \"ex_sala_ocupada\"", "23P01");

        assertThat(pd.getStatus()).isEqualTo(409);
        assertThat(pd.getDetail()).isEqualTo("A sala já está ocupada nesse horário.");
        assertThat(tratar("... \"ex_medico_ocupado\"", "23P01").getDetail())
                .isEqualTo("O médico já tem consulta nesse horário.");
        assertThat(tratar("... \"ex_paciente_ocupado\"", "23P01").getDetail())
                .isEqualTo("O paciente já tem consulta nesse horário.");
    }

    @Test
    void outraViolacaoNaoFalaDeHorario() {
        assertThat(tratar("duplicate key", "23505").getDetail())
                .isEqualTo("Dados conflitam com um registro existente.");
    }
}
