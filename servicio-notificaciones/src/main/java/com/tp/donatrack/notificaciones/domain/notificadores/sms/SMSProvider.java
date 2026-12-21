package com.tp.donatrack.notificaciones.domain.notificadores.sms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "sms.provider", havingValue = "simulacion", matchIfMissing = true)
public class SMSProvider implements iSMSProvider {

    private static final Logger logger = LoggerFactory.getLogger(SMSProvider.class);

    @Override
    public void enviarSMS(String numero, String mensaje) {
        logger.info("--- SIMULACIÓN: Enviando SMS a {} ---", numero);
        logger.info("Mensaje: {}", mensaje);
    }
}