package com.tp.donatrack.tasks;

import com.tp.commons.dtos.logistica.DonacionSegmentadaListaParaEntregarALogisticaDTO;
import com.tp.donatrack.clients.LogisticaQueueClient;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;
import com.tp.donatrack.domain.persona.Persona;
import com.tp.donatrack.domain.ubicacion.Direccion;
import com.tp.donatrack.services.DonacionService;
import com.tp.donatrack.services.EntidadBeneficiariaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class DonacionesListasParaEntregarCron {
    private static final Logger logger = LoggerFactory.getLogger(DonacionesListasParaEntregarCron.class);
    private static final int LIMITE_LOTE = 100;

    private final EntidadBeneficiariaService entidadBeneficiariaService;
    private final DonacionService donacionService;
    private final LogisticaQueueClient logisticaQueueClient;

    @Value("${donatrack.cron.donaciones-listas.ejecutar-al-iniciar:false}")
    private boolean ejecutarAlIniciar;

    public DonacionesListasParaEntregarCron(
            DonacionService donacionService,
            EntidadBeneficiariaService entidadBeneficiariaService,
            LogisticaQueueClient logisticaQueueClient
    ) {
        this.donacionService = donacionService;
        this.entidadBeneficiariaService = entidadBeneficiariaService;
        this.logisticaQueueClient = logisticaQueueClient;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ejecutarAlIniciarSiCorresponde() {
        if (!ejecutarAlIniciar) {
            return;
        }
        logger.info("Ejecución inmediata al iniciar habilitada "
                + "(donatrack.cron.donaciones-listas.ejecutar-al-iniciar=true).");
        enviarDonacionesListasParaEntregar();
    }

    @Transactional
    @Scheduled(cron = "${donatrack.cron.donaciones-listas:0/15 * * * * *}")
    public void enviarDonacionesListasParaEntregar() {
        logger.info("Iniciando procesamiento de cron para donaciones listas para entregar...");

        List<DonacionSegmentada> donacionesListasParaEntregar = new ArrayList<>(
                donacionService.obtenerDonacionesSegmentadas(EstadoDonacionSegmentada.LISTA_PARA_ENTREGAR, LIMITE_LOTE)
        );

        int restantes = LIMITE_LOTE - donacionesListasParaEntregar.size();
        if (restantes > 0) {
            donacionesListasParaEntregar.addAll(
                    donacionService.obtenerDonacionesSegmentadas(EstadoDonacionSegmentada.ASIGNACION_REALIZADA, restantes)
            );
        }

        if (donacionesListasParaEntregar.isEmpty()) {
            logger.info("No se encontraron donaciones listas para entregar ni con asignación realizada.");
            return;
        }

        Set<Long> idsPersonasJuridicas = donacionesListasParaEntregar.stream()
                .map(DonacionSegmentada::getEntidadBeneficiariaAsignadaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<EntidadBeneficiaria> entidades = entidadBeneficiariaService.listarPorPersonaJuridicaIds(idsPersonasJuridicas);

        Map<Long, EntidadBeneficiaria> mapaEntidades = new HashMap<>();
        for (EntidadBeneficiaria entidad : entidades) {
            indexarEntidad(mapaEntidades, entidad);
        }

        List<DonacionSegmentada> segmentadasAEnviar = donacionesListasParaEntregar.stream()
                .filter(segmentada -> resolverDireccion(mapaEntidades.get(segmentada.getEntidadBeneficiariaAsignadaId())) != null)
                .toList();

        int descartadas = donacionesListasParaEntregar.size() - segmentadasAEnviar.size();
        if (descartadas > 0) {
            List<Long> sinMatch = donacionesListasParaEntregar.stream()
                    .filter(s -> resolverDireccion(mapaEntidades.get(s.getEntidadBeneficiariaAsignadaId())) == null)
                    .map(DonacionSegmentada::getEntidadBeneficiariaAsignadaId)
                    .distinct()
                    .toList();
            logger.warn("Se descartaron {} donaciones segmentadas por no tener dirección de entrega válida "
                            + "(entidadBeneficiariaAsignadaId sin dirección: {}). Quedan en su estado actual para el próximo ciclo.",
                    descartadas, sinMatch);
        }

        if (segmentadasAEnviar.isEmpty()) {
            logger.info("Ninguna donación tiene dirección de entrega válida. No se envía lote.");
            return;
        }

        List<DonacionSegmentadaListaParaEntregarALogisticaDTO> bodyEnvio = segmentadasAEnviar.stream()
                .map(segmentada -> {
                    EntidadBeneficiaria entidad = mapaEntidades.get(segmentada.getEntidadBeneficiariaAsignadaId());
                    String direccionTexto = resolverDireccion(entidad);

                    return new DonacionSegmentadaListaParaEntregarALogisticaDTO(
                            segmentada.getId(),
                            segmentada.getEntidadBeneficiariaAsignadaId(),
                            direccionTexto,
                            segmentada.getBienes().size(),
                            segmentada.getSubCategoria().getUnidad()
                    );
                })
                .toList();
        try {
            this.logisticaQueueClient.enviarLoteDonaciones(bodyEnvio);
            logger.info("Se enviaron exitosamente {} donaciones.", bodyEnvio.size());

            for (DonacionSegmentada segmentada : segmentadasAEnviar) {
                if (segmentada.getEstado().isAsignada()) {
                    segmentada.listarParaEntrega("Sistema (Cron)");
                }
                segmentada.solicitarPlanificacion("Sistema (Cron)");
            }
        } catch (Exception e) {
            logger.error("Error al enviar lote de donaciones segmentadas: {}", e.getMessage(), e);
        }

        logger.info("Fin del procesamiento del cron..");
    }

    private static void indexarEntidad(Map<Long, EntidadBeneficiaria> mapa, EntidadBeneficiaria entidad) {
        if (entidad == null) {
            return;
        }
        if (entidad.getDatosDeEntidad() != null && entidad.getDatosDeEntidad().getId() != null) {
            mapa.putIfAbsent(entidad.getDatosDeEntidad().getId(), entidad);
        }
    }

    private static String resolverDireccion(EntidadBeneficiaria entidad) {
        if (entidad == null) {
            return null;
        }
        return resolverDireccionPersona(entidad.getDatosDeEntidad());
    }

    private static String resolverDireccionPersona(Persona persona) {
        if (persona == null || persona.getDireccion() == null) {
            return null;
        }
        Direccion direccion = persona.getDireccion();
        String texto = direccion.getDireccion();
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }
}