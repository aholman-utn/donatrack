package com.tp.donatrack.logistica.clients;

import com.tp.commons.config.ServiceToken;
import com.tp.commons.dtos.logistica.SegmentoLogistico;
import com.tp.commons.dtos.logistica.TrazaSegmentoLogistico;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.function.Supplier;

@Component
public class DonacionesPanelClient {
    private static final ParameterizedTypeReference<List<SegmentoLogistico>> SEGMENTOS = new ParameterizedTypeReference<>() {};
    private final RestClient http;

    /**
     * Timeouts en ms, configurables. Donaciones corre en Render free y consulta una base remota:
     * con 8 s de lectura, /estados se cortaba y el panel de recorridos daba 500.
     */
    public DonacionesPanelClient(@Value("${services.donaciones.url:http://localhost:8080}") String url, ServiceToken token,
                                 @Value("${services.donaciones.connect-timeout-ms:5000}") int connectTimeout,
                                 @Value("${services.donaciones.read-timeout-ms:30000}") int readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        http = RestClient.builder().baseUrl(url + "/interno/logistica").requestFactory(factory)
                .requestInterceptor((request, body, next) -> {
                    request.getHeaders().setBearerAuth(token.emitir("LOGISTICA_DONACIONES"));
                    return next.execute(request, body);
                }).build();
    }

    public List<SegmentoLogistico> disponibles() {
        return ejecutar(() -> http.get().uri("/disponibles").retrieve().body(SEGMENTOS));
    }

    public List<SegmentoLogistico> estados(List<String> rutas) {
        return ejecutar(() -> http.post().uri("/estados").body(rutas).retrieve().body(SEGMENTOS));
    }

    public List<SegmentoLogistico> estadosSegmentos(List<Long> segmentos) {
        return ejecutar(() -> http.post().uri("/estados-segmentos").body(segmentos).retrieve().body(SEGMENTOS));
    }

    public List<TrazaSegmentoLogistico> trazas(List<Long> segmentos) {
        return ejecutar(() -> http.post().uri("/trazas").body(segmentos)
                .retrieve().body(new ParameterizedTypeReference<List<TrazaSegmentoLogistico>>() {}));
    }

    public List<SegmentoLogistico> reservar(String ruta, List<Long> segmentos) {
        return ejecutar(() -> http.post().uri("/{ruta}/reservar", ruta).body(segmentos).retrieve().body(SEGMENTOS));
    }

    public void iniciar(String ruta, List<Long> segmentos) {
        ejecutar(() -> http.post().uri("/{ruta}/iniciar", ruta).body(segmentos).retrieve().toBodilessEntity());
    }

    public void llegada(String ruta, Long segmento) {
        ejecutar(() -> http.post().uri("/{ruta}/{id}/llegada", ruta, segmento).retrieve().toBodilessEntity());
    }

    public void fallar(String ruta, Long segmento, String motivo) {
        ejecutar(() -> http.post().uri("/{ruta}/{id}/fallar", ruta, segmento)
                .body(new FalloEntregaRequest(motivo)).retrieve().toBodilessEntity());
    }

    private record FalloEntregaRequest(String motivo) {}

    private <T> T ejecutar(Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 409) {
                var detalle = error.getResponseBodyAs(ProblemDetail.class);
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        detalle == null ? "El estado de la donación cambió." : detalle.getDetail());
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Donaciones no pudo completar la operación.");
        } catch (ResourceAccessException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Donaciones no está disponible. Volvé a intentar.");
        } catch (RestClientException error) {
            // Un timeout al leer la respuesta llega como RestClientException (no ResourceAccessException):
            // sin este catch salia como 500.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Donaciones tardó demasiado en responder. Volvé a intentar.");
        }
    }
}
