package com.healthsys.patient.seguranca;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CifraDeCpfTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres";
    private final CifraDeCpf cifra = new CifraDeCpf(SEGREDO);

    @Test
    void cifraEDecifraDeVolta() {
        String gravado = cifra.cifrar("52998224725");

        assertThat(gravado).startsWith("v1:").doesNotContain("52998224725");
        assertThat(cifra.decifrar(gravado)).isEqualTo("52998224725");
    }

    @Test
    void mesmoCpfGeraTextosDiferentesACadaGravacao() {
        // IV aleatório: olhando a tabela não dá para saber que dois pacientes têm o mesmo CPF.
        assertThat(cifra.cifrar("52998224725")).isNotEqualTo(cifra.cifrar("52998224725"));
    }

    @Test
    void indiceEhSempreOMesmoParaOMesmoCpf() {
        assertThat(cifra.indice("52998224725"))
                .isEqualTo(cifra.indice("52998224725"))
                .isNotEqualTo(cifra.indice("11144477735"))
                .hasSize(64)
                .matches("[0-9a-f]{64}");
    }

    @Test
    void outroSegredoGeraOutroIndiceENaoDecifra() {
        CifraDeCpf outra = new CifraDeCpf("outro-segredo-tambem-com-mais-de-32-caracteres");

        assertThat(outra.indice("52998224725")).isNotEqualTo(cifra.indice("52998224725"));
        assertThatThrownBy(() -> outra.decifrar(cifra.cifrar("52998224725")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void dadoAdulteradoEhRecusado() {
        byte[] bytes = Base64.getDecoder().decode(cifra.cifrar("52998224725").substring(3));
        bytes[bytes.length - 1] ^= 1; // muda um bit da etiqueta GCM
        String adulterado = "v1:" + Base64.getEncoder().encodeToString(bytes);

        assertThatThrownBy(() -> cifra.decifrar(adulterado)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void nuloContinuaNulo() {
        assertThat(cifra.cifrar(null)).isNull();
        assertThat(cifra.decifrar(null)).isNull();
        assertThat(cifra.indice(null)).isNull();
    }

    @Test
    void recusaSegredoCurto() {
        assertThatThrownBy(() -> new CifraDeCpf("curto")).isInstanceOf(IllegalStateException.class);
    }

    /**
     * O script de carga (infra/seed/gerar_pacientes.py) calcula o índice em Python.
     * Este valor foi gerado por ele com o mesmo segredo: se um lado mudar o esquema, o teste avisa.
     */
    @Test
    void indiceBateComOScriptDeCarga() {
        assertThat(cifra.indice("52998224725"))
                .isEqualTo("4a92050c79f449adc52b612488493db8e6eb84ea437e95b57ba20838ca2f2b5a");
    }
}
