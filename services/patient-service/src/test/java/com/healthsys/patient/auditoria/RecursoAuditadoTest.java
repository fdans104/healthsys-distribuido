package com.healthsys.patient.auditoria;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecursoAuditadoTest {

    @Test
    void leiturasDeUmPacienteSaoRegistradas() {
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.DADOS_CADASTRAIS, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/historico"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.FICHA_CLINICA, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/alergias"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.FICHA_CLINICA, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/ficha.pdf"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.FICHA_PDF, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/anexos/3/conteudo"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.DOCUMENTOS, 7));
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/foto"))
                .contains(new RecursoAuditado.Acesso(RecursoAuditado.FOTO, 7));
    }

    @Test
    void listaRelatorioEscritaEOProprioRegistroNaoEntram() {
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes")).isEmpty();
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/relatorio")).isEmpty();
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/exportar.csv")).isEmpty();
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/7/acessos")).isEmpty();
        assertThat(RecursoAuditado.classificar("PUT", "/api/v1/pacientes/7")).isEmpty();
        assertThat(RecursoAuditado.classificar("POST", "/api/v1/pacientes/7/alergias")).isEmpty();
        assertThat(RecursoAuditado.classificar("GET", "/api/v1/pacientes/99999999999")).isEmpty();
    }
}
