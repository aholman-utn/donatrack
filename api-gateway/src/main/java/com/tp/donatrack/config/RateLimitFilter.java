package com.tp.donatrack.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitacion de solicitudes (rate limiting) en el punto de entrada del sistema.
 *
 * Usa el algoritmo token bucket (Bucket4j) y mide por IP de cliente:
 *  - un limite general para todo el trafico;
 *  - un limite mas estricto para login y registro, que frena la fuerza bruta
 *    de contrasenas y el alta masiva de cuentas.
 *
 * Al superar el limite responde 429 (Too Many Requests) con el header Retry-After.
 * Los contadores viven en memoria: si el gateway se reinicia se pierden, y no se
 * comparten entre instancias (para eso haria falta un almacen externo como Redis).
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final long MAX_CLIENTES = 10_000;

    private final boolean habilitado;
    private final long generalPorSegundo;
    private final long generalRafaga;
    private final long authPorMinuto;

    private final ConcurrentHashMap<String, Bucket> generales = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> autenticacion = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${ratelimit.enabled:true}") boolean habilitado,
            @Value("${ratelimit.general.per-second:20}") long generalPorSegundo,
            @Value("${ratelimit.general.burst:40}") long generalRafaga,
            @Value("${ratelimit.auth.per-minute:10}") long authPorMinuto) {
        this.habilitado = habilitado;
        this.generalPorSegundo = generalPorSegundo;
        this.generalRafaga = generalRafaga;
        this.authPorMinuto = authPorMinuto;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // El preflight de CORS no cuenta: lo resuelve el CorsWebFilter.
        if (!habilitado || HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        String cliente = ipCliente(request);
        String path = request.getPath().value();

        ConsumptionProbe general = bucket(generales, cliente, this::bucketGeneral).tryConsumeAndReturnRemaining(1);
        if (!general.isConsumed()) {
            return rechazar(exchange, general);
        }

        if (esAutenticacion(path, request.getMethod())) {
            ConsumptionProbe auth = bucket(autenticacion, cliente, this::bucketAuth).tryConsumeAndReturnRemaining(1);
            if (!auth.isConsumed()) {
                return rechazar(exchange, auth);
            }
        }
        return chain.filter(exchange);
    }

    /** Login y registros: POST sobre /api/auth/login, /api/auth/registro/** y /api/auth/social/**. */
    private boolean esAutenticacion(String path, HttpMethod metodo) {
        return HttpMethod.POST.equals(metodo)
                && (path.equals("/api/auth/login")
                || path.startsWith("/api/auth/registro/")
                || path.startsWith("/api/auth/social/"));
    }

    private Bucket bucket(ConcurrentHashMap<String, Bucket> mapa, String cliente,
                          java.util.function.Supplier<Bucket> fabrica) {
        // Cota de memoria: ante un ataque con muchas IPs distintas, se descartan los contadores viejos.
        if (mapa.size() > MAX_CLIENTES) {
            mapa.clear();
        }
        return mapa.computeIfAbsent(cliente, c -> fabrica.get());
    }

    private Bucket bucketGeneral() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(generalRafaga)
                        .refillGreedy(generalPorSegundo, Duration.ofSeconds(1)).build())
                .build();
    }

    private Bucket bucketAuth() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(authPorMinuto)
                        .refillGreedy(authPorMinuto, Duration.ofMinutes(1)).build())
                .build();
    }

    /** IP real del cliente: detras de Render llega en X-Forwarded-For (el primer valor). */
    private String ipCliente(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddress() != null && request.getRemoteAddress().getAddress() != null
                ? request.getRemoteAddress().getAddress().getHostAddress()
                : "desconocido";
    }

    private Mono<Void> rechazar(ServerWebExchange exchange, ConsumptionProbe probe) {
        // Segundos hasta el proximo token, redondeando hacia arriba (minimo 1).
        long nanos = probe.getNanosToWaitForRefill();
        long segundos = Math.max(1, (nanos + 999_999_999L) / 1_000_000_000L);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("Retry-After", String.valueOf(segundos));
        String cuerpo = "{\"status\":429,\"error\":\"Too Many Requests\","
                + "\"message\":\"Superaste el limite de solicitudes. Reintenta en " + segundos + " segundos.\"}";
        DataBuffer buffer = response.bufferFactory().wrap(cuerpo.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /** Despues del filtro de path original y antes del ruteo. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
