package com.tp.donatrack.notificaciones.domain.notificadores.whatsapp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "whatsapp.provider", havingValue = "whapi", matchIfMissing = true)
public class WhapiWhatsApp implements iWhatsAppProvider {
    private static final Logger logger = LoggerFactory.getLogger(WhapiWhatsApp.class);

    @Value("${whapi.api.token}")
    private String apiToken;

    private static final String API_URL_TEXT = "https://gate.whapi.cloud/messages/text";

    private final RestTemplate restTemplate;

    public WhapiWhatsApp() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public void enviarWhatsApp(String numero, String mensaje, String asunto) {
        String numeroNormalizado = normalizarNumero(numero);
        logger.info("--- ENVIANDO WHATSAPP VIA WHAPI A {} (orig: {}) ---", numeroNormalizado, numero);
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiToken);
            headers.set("Accept", "application/json");

            Map<String, String> body = new HashMap<>();
            body.put("to", numeroNormalizado);
            String mensajeFinal = mensaje;
            if (asunto != null && !asunto.trim().isEmpty()) {
                mensajeFinal = "*" + asunto.trim() + "*\n\n" + mensaje;
            }
            body.put("body", mensajeFinal);

            HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(API_URL_TEXT, request, String.class);

            logger.info("Mensaje entregado via Whapi (HTTP {}): {}", response.getStatusCode().value(), response.getBody());

        } catch (RestClientResponseException e) {
            logger.error("Error de API Whapi al mandar texto (HTTP {}): {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new RuntimeException("Falló la API de Whapi: " + e.getStatusCode().value());
        } catch (Exception e) {
            logger.error("Error inesperado enviando WhatsApp a {}: {}", numeroNormalizado, e.getMessage(), e);
            throw new RuntimeException("Error inesperado enviando WhatsApp", e);
        }
    }

    /**
     * Limpia símbolos y normaliza números móviles argentinos (ej. +54 11-3430-2227 -> 5491134302227).
     */
    static String normalizarNumero(String numero) {
        if (numero == null) return "";
        String digitos = numero.replaceAll("[^0-9]", "");
        if (digitos.startsWith("54") && !digitos.startsWith("549") && digitos.length() == 12) {
            return "549" + digitos.substring(2);
        }
        if (digitos.length() == 10 && !digitos.startsWith("54")) {
            return "549" + digitos;
        }
        return digitos;
    }
}