package com.healthsys.triage.profissional;

import com.healthsys.triage.exception.RecursoNaoEncontradoException;
import com.healthsys.triage.paciente.ChamadaResiliente;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Comunicação síncrona com o auth-service: confirma o médico antes de marcar a consulta e guarda o nome
 * e a especialidade dele. Assim o nome vem do servidor, nunca do que o navegador enviou.
 * Mesma proteção da chamada ao patient-service: timeout, nova tentativa e circuit breaker.
 */
@Component
public class ProfissionalClient {

    private final RestClient http;
    private final CircuitBreaker circuito;
    private final Retry novaTentativa;

    public ProfissionalClient(RestClient.Builder builder, @Value("${servicos.auth-url}") String urlAuth,
                              CircuitBreaker circuitoProfissionais, Retry novaTentativaProfissionais) {
        SimpleClientHttpRequestFactory tempos = new SimpleClientHttpRequestFactory();
        tempos.setConnectTimeout(2000);
        tempos.setReadTimeout(3000);
        this.http = builder.baseUrl(urlAuth).requestFactory(tempos).build();
        this.circuito = circuitoProfissionais;
        this.novaTentativa = novaTentativaProfissionais;
    }

    /** Lança 404 se o profissional não existir ou estiver desativado e 503 se o auth-service não responder. */
    public ProfissionalResumo buscar(Integer profissionalId, String authorization) {
        return ChamadaResiliente.executar(circuito, novaTentativa,
                () -> consultar(profissionalId, authorization),
                "O serviço de usuários está fora do ar e a proteção (circuit breaker) foi ativada. "
                        + "Tente novamente em alguns segundos.",
                "Não foi possível confirmar o médico: o serviço de usuários não respondeu. Tente novamente em instantes.");
    }

    private ProfissionalResumo consultar(Integer profissionalId, String authorization) {
        String naoEncontrado = "Médico " + profissionalId + " não encontrado ou desativado";
        try {
            ProfissionalResumo profissional = http.get()
                    .uri("/api/v1/profissionais/{id}", profissionalId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(ProfissionalResumo.class);
            if (profissional == null) {
                throw new RecursoNaoEncontradoException(naoEncontrado);
            }
            return profissional;
        } catch (HttpClientErrorException.NotFound e) {
            throw new RecursoNaoEncontradoException(naoEncontrado);
        }
    }
}
