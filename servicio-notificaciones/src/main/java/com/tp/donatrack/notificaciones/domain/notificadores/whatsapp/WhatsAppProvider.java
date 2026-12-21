package com.tp.donatrack.notificaciones.domain.notificadores.whatsapp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Proveedor de WhatsApp simulado para desarrollo o pruebas sin consumo de API externa.
 * Se activa con whatsapp.provider=simulacion.
 */
@Component
@ConditionalOnProperty(name = "whatsapp.provider", havingValue = "simulacion")
public class WhatsAppProvider implements iWhatsAppProvider {

    private static final Logger logger = LoggerFactory.getLogger(WhatsAppProvider.class);

    @Override
    public void enviarWhatsApp(String numero, String mensaje, String asunto) {
        logger.info("--- SIMULACIÓN: Enviando WhatsApp a {} ---", numero);
        logger.info("Asunto: {} | Mensaje: {}", asunto, mensaje);
    }
}