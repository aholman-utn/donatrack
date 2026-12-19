package com.tp.donatrack.logistica.services;

import com.tp.commons.config.RabbitMQCommonsConfig;
import com.tp.donatrack.logistica.domain.Envio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ConfirmacionEntregaListener {

    private static final Logger logger = LoggerFactory.getLogger(ConfirmacionEntregaListener.class);
    private final RutaService rutaService;
    private final EnviosService enviosService;

    public ConfirmacionEntregaListener(RutaService rutaService, EnviosService enviosService) {
        this.rutaService = rutaService;
        this.enviosService = enviosService;
    }

    @RabbitListener(queues = RabbitMQCommonsConfig.COLA_CONFIRMACION_ENTREGA)
    public void recibirConfirmacionEntrega(Long donacionSegmentadaId) {
        logger.info("Recibida confirmación de entrega para la donación segmentada ID: {}", donacionSegmentadaId);
        try {
            if (donacionSegmentadaId == null) {
                logger.warn("Se recibió una confirmación de entrega con ID nulo.");
                return;
            }
            Optional<Envio> envioOpt = rutaService.buscarEnvioPorSegmentada(donacionSegmentadaId);
            if (envioOpt.isEmpty()) {
                logger.warn("No se encontró un envío asociado a la donación segmentada ID: {}", donacionSegmentadaId);
                return;
            }
            enviosService.registrarEntregaExitosa(envioOpt.get().getId(), "Confirmada por la entidad beneficiaria");
            logger.info("Envío {} marcado como entregado exitosamente.", envioOpt.get().getId());
        } catch (Exception e) {
            logger.error("Error al procesar la confirmación de entrega para donación segmentada {}: {}",
                    donacionSegmentadaId, e.getMessage(), e);
        }
    }
}