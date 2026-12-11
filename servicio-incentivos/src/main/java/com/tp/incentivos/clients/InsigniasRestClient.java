package com.tp.incentivos.clients;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Component
public class InsigniasRestClient {
    private final RestTemplate restTemplate;
    private final String n8nWebhookUrl;
    private final String webhookToken;

    public InsigniasRestClient(
            RestTemplate restTemplate,
            @Value("${n8n.webhook.url}") String n8nWebhookUrl,
            @Value("${n8n.webhook.token:}") String webhookToken) {
        this.restTemplate = restTemplate;
        this.n8nWebhookUrl = n8nWebhookUrl;
        this.webhookToken = webhookToken;
    }

    public void notificarInsigniaObtenida(
            String nombreDonante,
            String tituloMision,
            String descripcionMision) {
        Map<String, String> body = new HashMap<>();
        body.put("user", nombreDonante);
        body.put("nombreMision", tituloMision);
        body.put("descripcion", descripcionMision);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (!webhookToken.isBlank()) {
            headers.set("X-Donatrack-Webhook-Token", webhookToken);
        }

        restTemplate.postForEntity(n8nWebhookUrl, new HttpEntity<>(body, headers), Void.class);
    }
}
