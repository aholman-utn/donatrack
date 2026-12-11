package com.tp.incentivos.clients;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

class InsigniasRestClientTest {
    private static final String WEBHOOK_URL = "http://localhost:5678/webhook/nueva_insignia";
    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    @Test
    void sendsJsonAndTokenToWebhook() {
        server.expect(requestTo(WEBHOOK_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Donatrack-Webhook-Token", "token-de-prueba"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"user":"Ana","nombreMision":"Racha","descripcion":"Misión completada"}
                        """))
                .andRespond(withNoContent());

        new InsigniasRestClient(restTemplate, WEBHOOK_URL, "token-de-prueba")
                .notificarInsigniaObtenida("Ana", "Racha", "Misión completada");

        server.verify();
    }

    @Test
    void omitsBlankTokenAndPropagatesWebhookRejection() {
        server.expect(requestTo(WEBHOOK_URL))
                .andExpect(headerDoesNotExist("X-Donatrack-Webhook-Token"))
                .andRespond(withUnauthorizedRequest());
        var client = new InsigniasRestClient(restTemplate, WEBHOOK_URL, " ");

        assertThrows(HttpClientErrorException.Unauthorized.class,
                () -> client.notificarInsigniaObtenida("Ana", "Racha", "Misión completada"));
        server.verify();
    }
}
