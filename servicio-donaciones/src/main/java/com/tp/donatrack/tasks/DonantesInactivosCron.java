package com.tp.donatrack.tasks;

import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.donatrack.dtos.DonanteInactivoDTO;
import com.tp.donatrack.services.DonanteService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class DonantesInactivosCron {
    private static final Logger logger = LoggerFactory.getLogger(DonantesInactivosCron.class);
    private final NotificacionQueueClient notificacionQueueClient;
    private final DonanteService donanteService; 

    public DonantesInactivosCron(
            NotificacionQueueClient notificacionQueueClient,
        DonanteService donanteService
    ) {
        this.notificacionQueueClient = notificacionQueueClient;
        this.donanteService = donanteService;
    }

    /**
     * Se ejecuta una vez por día (por defecto a las 8:00, hora de Argentina).
     * Antes de avisar, reserva el aviso en la persona: si ya se avisó desde su última
     * interacción, no se repite. Si el encolado falla, libera la reserva para reintentar
     * en la próxima ejecución.
     */
    @Scheduled(cron = "${donatrack.cron.donantes-inactivos:0 0 8 * * *}", zone = "America/Argentina/Buenos_Aires")
    public void enviarNotificacionDonantesInactivos() {
        logger.info("Iniciando procesamiento de cron para donantes inactivos...");

        List<DonanteInactivoDTO> donantesInactivos = donanteService.obtenerDonantesSinInteraccionMasDeDias(20);
        int avisados = 0;

        for (DonanteInactivoDTO donante : donantesInactivos) {
            LocalDateTime fecha = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
            if (!donanteService.reservarAvisoInactividad(donante, fecha)) {
                continue;
            }
            try {
                String asunto = "¡Te extrañamos en Donatrack!";
                String mensaje = "Hace un tiempo que no registrás actividad. Tu ayuda es muy importante, ¡sumate con una nueva donación!";

                boolean enviado = notificacionQueueClient.notificar(
                        donante.getTipoNotificadorPreferido(),
                        donante.getContacto(),
                        mensaje,
                        asunto,
                        donante.getId()
                );
                if (enviado) {
                    avisados++;
                } else {
                    donanteService.liberarAvisoInactividad(donante.getId(), fecha);
                }
            } catch (Exception e) {
                donanteService.liberarAvisoInactividad(donante.getId(), fecha);
                logger.error("Error al notificar inactividad al donante {}", donante.getId(), e);
            }
        }

        logger.info("Fin del procesamiento del cron: {} avisos encolados de {} donantes inactivos.",
                avisados, donantesInactivos.size());
    }
}