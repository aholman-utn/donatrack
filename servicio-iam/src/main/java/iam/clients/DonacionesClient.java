package iam.clients;

import com.fasterxml.jackson.databind.JsonNode;
import iam.services.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.Optional;

@Component
public class DonacionesClient {

    private final RestClient restClient;
    private final JwtService jwtService;
    private final String donacionesBaseUrl;

    public DonacionesClient(
            JwtService jwtService,
            @Value("${donaciones.base-url:http://localhost:8080}") String donacionesBaseUrl
    ) {
        this.jwtService = jwtService;
        this.donacionesBaseUrl = donacionesBaseUrl;

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(30000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public Optional<Long> buscarIdentidadDonante(String email) {
        try {
            Long id = restClient.get()
                    .uri(donacionesBaseUrl + "/donantes/identidad")
                    .headers(h -> h.setBearerAuth(jwtService.tokenConsultaDonante(email)))
                    .retrieve()
                    .body(Long.class);
            return Optional.ofNullable(id);
        } catch (HttpClientErrorException.NotFound ignored) {
            return Optional.empty();
        }
    }

    public Optional<Long> buscarIdentidadEntidad(String email) {
        try {
            Long id = restClient.get()
                    .uri(donacionesBaseUrl + "/entidadBeneficiaria/identidad")
                    .headers(h -> h.setBearerAuth(jwtService.tokenRegistroEntidad(email)))
                    .retrieve()
                    .body(Long.class);
            return Optional.ofNullable(id);
        } catch (HttpClientErrorException.NotFound ignored) {
            return Optional.empty();
        }
    }

    public Long registrarDonantePublico(String email, String tipo, JsonNode datos) {
        return restClient.post()
                .uri(donacionesBaseUrl + "/donantes/registro-publico")
                .headers(h -> h.setBearerAuth(jwtService.tokenRegistroDonante(email)))
                .body(Map.of("tipo", tipo, "datos", datos))
                .retrieve()
                .body(Long.class);
    }

    public Long registrarEntidadPublica(String email, JsonNode datos) {
        return restClient.post()
                .uri(donacionesBaseUrl + "/entidadBeneficiaria/registro-publico")
                .headers(h -> h.setBearerAuth(jwtService.tokenRegistroEntidad(email)))
                .body(datos)
                .retrieve()
                .body(Long.class);
    }
}