package com.tp.donatrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final AtomicInteger pasaron = new AtomicInteger();
    private final GatewayFilterChain chain = exchange -> {
        pasaron.incrementAndGet();
        return Mono.empty();
    };

    private MockServerWebExchange get(String path, String ip) {
        return MockServerWebExchange.from(MockServerHttpRequest.get(path).header("X-Forwarded-For", ip));
    }

    private MockServerWebExchange login(String ip) {
        return MockServerWebExchange.from(MockServerHttpRequest.post("/api/auth/login").header("X-Forwarded-For", ip));
    }

    @Test
    void cortaConUn429CuandoSeAgotaElLimiteGeneral() {
        RateLimitFilter filtro = new RateLimitFilter(true, 1, 3, 100);

        for (int i = 0; i < 3; i++) {
            filtro.filter(get("/api/publico/entregas", "1.1.1.1"), chain).block();
        }
        MockServerWebExchange cuarto = get("/api/publico/entregas", "1.1.1.1");
        filtro.filter(cuarto, chain).block();

        assertThat(pasaron.get()).isEqualTo(3);
        assertThat(cuarto.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(cuarto.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("1");
    }

    @Test
    void elLoginTieneUnLimiteMasEstricto() {
        RateLimitFilter filtro = new RateLimitFilter(true, 100, 100, 2);

        filtro.filter(login("2.2.2.2"), chain).block();
        filtro.filter(login("2.2.2.2"), chain).block();
        MockServerWebExchange tercero = login("2.2.2.2");
        filtro.filter(tercero, chain).block();

        assertThat(pasaron.get()).isEqualTo(2);
        assertThat(tercero.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void cadaIpTieneSuPropioContador() {
        RateLimitFilter filtro = new RateLimitFilter(true, 1, 1, 100);

        filtro.filter(get("/api/publico/entregas", "3.3.3.3"), chain).block();
        MockServerWebExchange otraIp = get("/api/publico/entregas", "4.4.4.4");
        filtro.filter(otraIp, chain).block();

        assertThat(pasaron.get()).isEqualTo(2);
        assertThat(otraIp.getResponse().getStatusCode()).isNull();
    }

    @Test
    void elPreflightDeCorsNoConsumeElLimite() {
        RateLimitFilter filtro = new RateLimitFilter(true, 1, 1, 100);

        for (int i = 0; i < 5; i++) {
            filtro.filter(MockServerWebExchange.from(MockServerHttpRequest.options("/api/auth/login")
                    .header("X-Forwarded-For", "5.5.5.5")), chain).block();
        }
        assertThat(pasaron.get()).isEqualTo(5);
    }

    @Test
    void deshabilitadoDejaPasarTodo() {
        RateLimitFilter filtro = new RateLimitFilter(false, 1, 1, 1);

        for (int i = 0; i < 5; i++) {
            filtro.filter(login("6.6.6.6"), chain).block();
        }
        assertThat(pasaron.get()).isEqualTo(5);
    }
}
