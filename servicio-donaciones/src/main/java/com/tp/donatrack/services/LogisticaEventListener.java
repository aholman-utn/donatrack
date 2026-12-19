package com.tp.donatrack.services;

import com.tp.commons.config.RabbitMQCommonsConfig;
import com.tp.commons.dtos.logistica.EventoLogisticaDTO;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.DonacionSegmentadaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LogisticaEventListener {

    private static final Logger logger = LoggerFactory.getLogger(LogisticaEventListener.class);

    private final DonacionRepository donacionRepository;
    private final DonacionSegmentadaRepository donacionSegmentadaRepository;
    private final TrazabilidadService trazabilidadService;

    public LogisticaEventListener(
            DonacionRepository donacionRepository,
            DonacionSegmentadaRepository donacionSegmentadaRepository,
            TrazabilidadService trazabilidadService) {
        this.donacionRepository = donacionRepository;
        this.donacionSegmentadaRepository = donacionSegmentadaRepository;
        this.trazabilidadService = trazabilidadService;
    }

    @RabbitListener(queues = RabbitMQCommonsConfig.COLA_EVENTOS_DONACIONES, concurrency = "1")
    public void recibirEventoLogistica(EventoLogisticaDTO evento) {
        logger.info("Procesando evento logístico desde RabbitMQ: {} para donación segmentada ID: {}",
                evento.getTipoEvento(), evento.getDonacionSegmentadaId());

        try {
            switch (evento.getTipoEvento()) {
                case INICIO_RUTA -> procesarInicioRuta(evento);
                case LLEGADA_A_DESTINO -> procesarLlegadaADestino(evento);
                case ENTREGA_EXITOSA -> procesarEntregaExitosa(evento);
                case ENTREGA_FALLIDA -> procesarEntregaFallida(evento);
                default -> logger.warn("Tipo de evento desconocido: {}", evento.getTipoEvento());
            }
        } catch (Exception e) {
            // El evento se consume igual: sin DLQ configurada, propagar la excepción
            // haría que RabbitMQ lo re-encole indefinidamente.
            logger.error("Error al procesar el evento logístico {} para la donación {}: {}",
                    evento.getTipoEvento(), evento.getDonacionSegmentadaId(), e.getMessage(), e);
        }
    }

    private void procesarInicioRuta(EventoLogisticaDTO evento) {
        DonacionSegmentada segmentada = donacionSegmentadaRepository.findById(evento.getDonacionSegmentadaId()).orElse(null);
        if (segmentada != null && segmentada.getRutaLogisticaId() != null) return;
        if (segmentada != null) {
            if (List.of(EstadoDonacionSegmentada.EN_PLANIFICACION, EstadoDonacionSegmentada.EN_DEPOSITO)
                    .contains(segmentada.getEstado())
            ) {
                segmentada.iniciarTraslado("Sistema (RabbitMQ Listener)");
                logger.info("Donación segmentada ID {} transicionada a EN_TRASLADO", segmentada.getId());

                donacionSegmentadaRepository.save(segmentada);

                try {
                    trazabilidadService.notificarInicioDeRuta(segmentada);
                } catch (Exception notifEx) {
                    logger.error("El estado avanzó, pero falló la notificación de INICIO_RUTA: {}", notifEx.getMessage());
                }
            } else {
                logger.warn("Transición rechazada. La donación ID {} está en estado {}, no se puede iniciar ruta.", segmentada.getId(), segmentada.getEstado());
            }
        } else {
            logger.warn("Donación segmentada ID {} no encontrada localmente", evento.getDonacionSegmentadaId());
        }
    }

    private void procesarEntregaFallida(EventoLogisticaDTO evento) {
        DonacionSegmentada segmentada = donacionSegmentadaRepository.findById(evento.getDonacionSegmentadaId()).orElse(null);
        if (segmentada != null && segmentada.getRutaLogisticaId() != null) return;
        if (segmentada != null) {
            String motivo = evento.getDetalles() != null ? evento.getDetalles() : "Entrega fallida reportada por logística";
            segmentada.registrarEntregaFallida("Sistema (RabbitMQ)", motivo);
            logger.info("Entrega fallida registrada para donación segmentada ID {}", evento.getDonacionSegmentadaId());

            donacionSegmentadaRepository.save(segmentada);

            trazabilidadService.notificarEntregaNoSatisfactoria(segmentada, motivo);
        } else {
            logger.warn("Donación segmentada ID {} no encontrada localmente", evento.getDonacionSegmentadaId());
        }
    }

    private void procesarEntregaExitosa(EventoLogisticaDTO evento) {
        DonacionSegmentada segmentada = donacionSegmentadaRepository.findById(evento.getDonacionSegmentadaId()).orElse(null);

        if (segmentada != null && segmentada.getRutaLogisticaId() != null) return;
        if (segmentada != null) {
            if (EstadoDonacionSegmentada.EN_TRASLADO.equals(segmentada.getEstado())) {
                Donacion donacionPadre = donacionRepository.findDonacionByDonacionesSegmentadaId(segmentada.getId());

                if (donacionPadre != null) {
                    trazabilidadService.recepcionarEntrega(
                            donacionPadre.getId(),
                            segmentada.getId(),
                            evento.getTimestamp(),
                            evento.getDetalles()
                    );
                    logger.info("Donación segmentada ID {} procesada como ENTREGADA", segmentada.getId());
                } else {
                    logger.warn("No se encontró la Donación padre para el segmento ID {}", segmentada.getId());
                }
            } else {
                logger.warn("Transición rechazada. La donación ID {} está en estado {}, no se puede registrar entrega exitosa.", segmentada.getId(), segmentada.getEstado());
            }
        } else {
            logger.warn("Donación segmentada ID {} no encontrada localmente", evento.getDonacionSegmentadaId());
        }
    }

    private void procesarLlegadaADestino(EventoLogisticaDTO evento) {
        DonacionSegmentada segmentada = donacionSegmentadaRepository.findById(evento.getDonacionSegmentadaId()).orElse(null);
        if (segmentada != null && segmentada.getRutaLogisticaId() != null) {
            logger.info("Evento LLEGADA_A_DESTINO ignorado para donación segmentada ID {} porque pertenece a rutaLogisticaId={}",
                    segmentada.getId(), segmentada.getRutaLogisticaId());
            return;
        }
        if (segmentada != null) {
            segmentada.registrarLlegadaADestino("Sistema (RabbitMQ Listener)");
            if (segmentada.getLlegadaLogistica() == null) {
                segmentada.setLlegadaLogistica(
                        evento.getTimestamp() != null ? evento.getTimestamp() : java.time.LocalDateTime.now()
                );
            }
            logger.info("Donación segmentada ID {} marcada como en destino (llegadaLogistica={})",
                    segmentada.getId(), segmentada.getLlegadaLogistica());
            donacionSegmentadaRepository.save(segmentada);
        } else {
            logger.warn("Donación segmentada ID {} no encontrada localmente", evento.getDonacionSegmentadaId());
        }
    }
}