package com.healthsys.gateway.config;

import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Distribui as chamadas entre as réplicas (docker compose up --scale).
 * O DNS do Docker devolve o IP de todas, mas, por padrão, o gateway guardaria a resposta por muito tempo e
 * usaria sempre a mesma. Aqui ele alterna entre os IPs a cada conexão nova e consulta o DNS de novo a cada
 * 10 segundos, para enxergar réplicas que entraram ou saíram. As conexões são renovadas de tempos em tempos
 * (spring.cloud.gateway.httpclient.pool.max-life-time).
 */
@Configuration
public class BalanceamentoConfig {

    @Bean
    public HttpClientCustomizer alternarEntreReplicas() {
        return cliente -> cliente.resolver(dns -> dns
                .roundRobinSelection(true)
                .cacheMaxTimeToLive(Duration.ofSeconds(10)));
    }
}
