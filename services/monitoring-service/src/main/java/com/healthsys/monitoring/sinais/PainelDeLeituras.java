package com.healthsys.monitoring.sinais;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Guarda em memória a última leitura de cada leito (os monitores mandam uma a cada poucos segundos;
 * não faz sentido gravar todas no banco). Só os alertas são gravados.
 * Se um leito ocupado fica mais de 15 segundos sem mandar leitura, a tela mostra "sem sinal do monitor".
 */
@Component
public class PainelDeLeituras {

    public static final Duration TEMPO_SEM_SINAL = Duration.ofSeconds(15);

    private final Map<String, LeituraRecebida> ultimas = new ConcurrentHashMap<>();

    public void registrar(int unidadeId, String codigoLeito, LeituraSinais leitura, Instant agora) {
        ultimas.put(chave(unidadeId, codigoLeito), new LeituraRecebida(leitura, agora));
    }

    public Optional<LeituraRecebida> ultima(int unidadeId, String codigoLeito) {
        return Optional.ofNullable(ultimas.get(chave(unidadeId, codigoLeito)));
    }

    public void descartar(int unidadeId, String codigoLeito) {
        ultimas.remove(chave(unidadeId, codigoLeito));
    }

    /** O mesmo código existe em unidades diferentes. */
    private static String chave(int unidadeId, String codigoLeito) {
        return unidadeId + ":" + codigoLeito;
    }

    public static boolean semSinal(LeituraRecebida recebida, Instant agora) {
        return recebida == null || recebida.recebidaEm().plus(TEMPO_SEM_SINAL).isBefore(agora);
    }
}
