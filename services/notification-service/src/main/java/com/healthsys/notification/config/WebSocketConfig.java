package com.healthsys.notification.config;

import com.healthsys.notification.tempo_real.CanalWebSocket;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Registra o canal WebSocket de tempo real (RNF06). */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    public static final String CAMINHO = "/api/v1/notificacoes/ws";

    private final CanalWebSocket canal;

    public WebSocketConfig(CanalWebSocket canal) {
        this.canal = canal;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registro) {
        // O site chega pelo nginx/gateway no mesmo endereço; a origem não dá acesso a nada sem o token.
        registro.addHandler(canal, CAMINHO).setAllowedOriginPatterns("*");
    }
}
