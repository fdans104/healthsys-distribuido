package com.healthsys.monitoring.sinais;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReceptorMqttTest {

    @Test
    void codigoDoLeitoVemDoTopico() {
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/leitos/UTI-01/sinais"))
                .isEqualTo(new ReceptorMqtt.Origem(1, "UTI-01"));
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/leitos/enf-02/sinais"))
                .isEqualTo(new ReceptorMqtt.Origem(1, "ENF-02"));
    }

    @Test
    void topicoDeOutraUnidadeDizDeQualUnidadeEOLeito() {
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/unidades/2/leitos/EMG-01/sinais"))
                .isEqualTo(new ReceptorMqtt.Origem(2, "EMG-01"));
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/unidades/x/leitos/EMG-01/sinais")).isNull();
    }

    @Test
    void topicoForaDoFormatoEIgnorado() {
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/leitos//sinais")).isNull();
        assertThat(ReceptorMqtt.origemDoTopico("outro/leitos/UTI-01/sinais")).isNull();
        assertThat(ReceptorMqtt.origemDoTopico("healthsys/leitos/UTI-01")).isNull();
        assertThat(ReceptorMqtt.origemDoTopico(null)).isNull();
    }
}
