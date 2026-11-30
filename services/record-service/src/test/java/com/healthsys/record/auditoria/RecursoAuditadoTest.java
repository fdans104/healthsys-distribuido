package com.healthsys.record.auditoria;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecursoAuditadoTest {

    @Test
    void leiturasDoProntuarioSaoRegistradas() {
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/7"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.PRONTUARIO, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/7/consultas"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.PRONTUARIO, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/7/medicamentos"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.PRONTUARIO, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/7/prontuario.pdf"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.PRONTUARIO_PDF, 7));
    }

    @Test
    void relatorioEscritaEOProprioRegistroNaoEntram() {
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/relatorio/produtividade")).isEmpty();
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/prontuarios/7/acessos")).isEmpty();
        assertThat(RecursoAuditado.classificar("POST", "/api/v1/prontuarios/7/consultas")).isEmpty();
    }
}
