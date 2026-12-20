package com.tp.donatrack.controllers;

import com.tp.donatrack.clients.NotificacionesRestClient;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.donacion.FotoRecepcion;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;
import com.tp.donatrack.domain.trazabilidad.EventoTrazabilidad;
import com.tp.donatrack.dtos.ConfirmarRecepcionRequest;
import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.DonacionSegmentadaRepository;
import com.tp.donatrack.repositories.EntidadBeneficiariaRepository;
import com.tp.donatrack.repositories.FotoRecepcionRepository;
import com.tp.donatrack.services.TrazabilidadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.tp.donatrack.clients.LogisticaQueueClient;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Portal de la entidad beneficiaria: donaciones asignadas, confirmación de
 * recepción con fotos y aviso de entrega no recibida.
 * Todas las operaciones se limitan a la entidad del JWT (claim entidad_beneficiaria_id).
 */
@RestController
@RequestMapping("/entidades/me")
public class PortalEntidadController {

    private static final Logger logger = LoggerFactory.getLogger(PortalEntidadController.class);
    private static final int MAX_FOTOS = 4;
    private static final Set<String> TIPOS_FOTO = Set.of("image/jpeg", "image/png", "image/webp");

    private final EntidadBeneficiariaRepository entidades;
    private final DonacionRepository donaciones;
    private final DonacionSegmentadaRepository segmentos;
    private final FotoRecepcionRepository fotos;
    private final TrazabilidadService trazabilidad;
    private final NotificacionesRestClient notificaciones;

    private final LogisticaQueueClient logisticaQueueClient;

    public PortalEntidadController(
            EntidadBeneficiariaRepository entidades,
            DonacionRepository donaciones,
            FotoRecepcionRepository fotos,
            TrazabilidadService trazabilidad,
            NotificacionesRestClient notificaciones,
            DonacionSegmentadaRepository segmentos,
            LogisticaQueueClient logisticaQueueClient
    ) {
        this.segmentos = segmentos;
        this.notificaciones = notificaciones;
        this.entidades = entidades;
        this.donaciones = donaciones;
        this.fotos = fotos;
        this.trazabilidad = trazabilidad;
        this.logisticaQueueClient = logisticaQueueClient;
    }

    @GetMapping("/donaciones")
    @Transactional(readOnly = true)
    public List<DonacionRecibida> donaciones(@AuthenticationPrincipal Jwt jwt) {
        EntidadBeneficiaria entidad = titular(jwt);
        Long personaId = entidad.getDatosDeEntidad().getId();
        logger.info("Consultando donaciones: entidadId={}, personaId={}", entidad.getIdEntidadBeneficiaria(), personaId);

        List<DonacionSegmentada> propios = new ArrayList<>();
        List<DonacionRecibida> resultado = new ArrayList<>();
        List<Donacion> lista = donaciones.findConSegmentosAsignadosA(personaId);
        lista.forEach(d -> d.getDonacionesSegmentadas().stream()
                .filter(s -> personaId.equals(s.getEntidadBeneficiariaAsignadaId())).forEach(propios::add));

        Map<Long, List<Long>> fotosPorSegmento = propios.isEmpty() ? Map.of()
                : fotos.findIdsPorSegmento(propios.stream().map(DonacionSegmentada::getId).toList()).stream()
                .collect(Collectors.groupingBy(f -> (Long) f[0],
                        Collectors.mapping(f -> (Long) f[1], Collectors.toList())));

        for (Donacion d : lista) {
            List<Segmento> segmentos = d.getDonacionesSegmentadas().stream()
                    .filter(s -> personaId.equals(s.getEntidadBeneficiariaAsignadaId()))
                    .map(s -> segmento(s, fotosPorSegmento.getOrDefault(s.getId(), List.of())))
                    .toList();
            resultado.add(new DonacionRecibida(d.getId(), d.getDescripcion(), d.getFechaIngreso(),
                    d.getDonante() != null ? d.getDonante().getNombreCompleto() : null, segmentos));
        }
        resultado.sort(Comparator.comparing(DonacionRecibida::fechaIngreso,
                Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        logger.info("Devolviendo {} donaciones ({} segmentos) para personaId={}", resultado.size(), propios.size(), personaId);
        return resultado;
    }

    /**
     * Confirma la recepción de una donación en traslado.
     */

    @PostMapping("/donaciones/{idDonacion}/segmentos/{idSegmento}/recepcion")
    @Transactional
    public Object confirmarRecepcion(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long idDonacion,
            @PathVariable Long idSegmento,
            @RequestBody(required = false) ConfirmarRecepcionRequest body
    ) {
        EntidadBeneficiaria entidad = titular(jwt);
        List<String> urls = (body == null || body.fotosUrls() == null) ? List.of()
                : body.fotosUrls().stream()
                .filter(u -> u != null && !u.isBlank())
                .map(String::trim)
                .toList();

        logger.info("Confirmando recepción: entidadId={}, idDonacion={}, idSegmento={}, fotosRecibidas={}",
                entidad.getIdEntidadBeneficiaria(), idDonacion, idSegmento, urls.size());

        DonacionSegmentada segmento = segmentoPropio(entidad, idDonacion, idSegmento);
        if (!EstadoDonacionSegmentada.EN_TRASLADO.equals(segmento.getEstado())) {
            logger.warn("No se puede confirmar recepción de idSegmento={}: estado actual={}", idSegmento, segmento.getEstado());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede confirmar una donación que está en camino.");
        }
        validarLlegada(segmento);

        if (urls.size() > MAX_FOTOS) {
            logger.warn("Cantidad de fotos excedida para idSegmento={}: {} (máximo={})", idSegmento, urls.size(), MAX_FOTOS);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Podés cargar hasta " + MAX_FOTOS + " fotos.");
        }

        urls.forEach(segmento::agregarFotoEntrega);

        String detalle = "Recepción confirmada por " + entidad.getDatosDeEntidad().getRazonSocial()
                + (urls.isEmpty() ? "" : " con " + urls.size() + (urls.size() == 1 ? " foto" : " fotos"));
        var traza = trazabilidad.confirmarRecepcion(segmento, LocalDateTime.now(), detalle);
        logisticaQueueClient.confirmarEntregaPorEntidad(idSegmento);

        logger.info("Recepción confirmada: idDonacion={}, idSegmento={}, fotosGuardadas={}", idDonacion, idSegmento, urls.size());
        return traza;
    }

    public record NoRecibidaRequest(String motivo) {}

    /** La entidad informa que no recibió una donación en traslado; queda para revisión de administración. */
    @PostMapping("/donaciones/{idDonacion}/segmentos/{idSegmento}/no-recibida")
    @Transactional
    public Object informarNoRecibida(@AuthenticationPrincipal Jwt jwt, @PathVariable Long idDonacion,
                                     @PathVariable Long idSegmento, @RequestBody NoRecibidaRequest request) {
        EntidadBeneficiaria entidad = titular(jwt);
        logger.info("Informando entrega no recibida: entidadId={}, idDonacion={}, idSegmento={}",
                entidad.getIdEntidadBeneficiaria(), idDonacion, idSegmento);
        DonacionSegmentada segmento = segmentoPropio(entidad, idDonacion, idSegmento);
        String motivo = request == null || request.motivo() == null ? "" : request.motivo().trim();
        if (motivo.isEmpty() || motivo.length() > 500) {
            logger.warn("Motivo inválido al informar entrega no recibida para idSegmento={} (longitud={})", idSegmento, motivo.length());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contanos brevemente qué pasó (hasta 500 caracteres).");
        }
        if (!EstadoDonacionSegmentada.EN_TRASLADO.equals(segmento.getEstado())) {
            logger.warn("No se puede informar entrega no recibida de idSegmento={}: estado actual={}", idSegmento, segmento.getEstado());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede informar una donación que está en camino.");
        }
        validarLlegada(segmento);
        var traza = trazabilidad.reportarNoRecibida(idDonacion, idSegmento,
                entidad.getDatosDeEntidad().getRazonSocial(), motivo);
        logger.info("Entrega no recibida reportada: idDonacion={}, idSegmento={}", idDonacion, idSegmento);
        return traza;
    }

    @GetMapping("/avisos")
    @Transactional(readOnly = true)
    public List<AvisoEntidad> avisos(@AuthenticationPrincipal Jwt jwt) {
        EntidadBeneficiaria entidad = titular(jwt);
        Long personaId = entidad.getDatosDeEntidad().getId();
        logger.info("Consultando avisos: entidadId={}, personaId={}", entidad.getIdEntidadBeneficiaria(), personaId);
        List<AvisoEntidad> resultado = new ArrayList<>();
        for (Donacion donacion : donaciones.findConSegmentosAsignadosA(personaId)) {
            for (DonacionSegmentada segmento : donacion.getDonacionesSegmentadas()) {
                if (personaId.equals(segmento.getEntidadBeneficiariaAsignadaId()) && segmento.getLlegadaLogistica() != null) {
                    resultado.add(new AvisoEntidad(-segmento.getId(), "Una donación llegó a tu entidad",
                            "Revisá el segmento #" + segmento.getId() + " en Donaciones recibidas.",
                            segmento.getLlegadaLogistica(), segmento.getId()));
                }
            }
        }
        logger.info("Avisos locales encontrados para personaId={}: {}", personaId, resultado.size());
        try {
            logger.info("Llamando a notificaciones.avisosDe(personaId={})", personaId);
            var avisosNotificaciones = notificaciones.avisosDe(personaId);
            logger.info("notificaciones.avisosDe(personaId={}) devolvió {} avisos", personaId, avisosNotificaciones.size());
            avisosNotificaciones.stream()
                    .map(a -> new AvisoEntidad(a.id(), a.asunto(), a.mensaje(), a.fecha(), null))
                    .forEach(resultado::add);
        } catch (RestClientException e) {
            if (e instanceof RestClientResponseException rre) {
                logger.error("Error HTTP consultando avisos en notificaciones para personaId={}: status={}, body={}",
                        personaId, rre.getStatusCode(), rre.getResponseBodyAsString(), rre);
            } else {
                logger.error("Error de comunicación consultando avisos en notificaciones para personaId={}: {}",
                        personaId, e.getMessage(), e);
            }
            if (resultado.isEmpty()) {
                logger.error("Sin avisos locales para personaId={}; respondiendo 503 SERVICE_UNAVAILABLE", personaId);
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudieron cargar los avisos.", e);
            }
            logger.warn("Devolviendo {} avisos locales para personaId={} pese al fallo de notificaciones", resultado.size(), personaId);
        }
        resultado.sort(Comparator.comparing(AvisoEntidad::fecha, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        logger.info("Devolviendo {} avisos totales para personaId={}", resultado.size(), personaId);
        return resultado;
    }

    public record AvisoEntidad(Long id, String asunto, String mensaje, LocalDateTime fecha, Long segmentoId) {}

    @GetMapping("/fotos/{idFoto}")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> foto(@AuthenticationPrincipal Jwt jwt, @PathVariable Long idFoto) {
        EntidadBeneficiaria entidad = titular(jwt);
        logger.info("Solicitando foto: idFoto={}, entidadId={}", idFoto, entidad.getIdEntidadBeneficiaria());
        FotoRecepcion foto = fotos.findByIdAndEntidadBeneficiariaId(idFoto, entidad.getIdEntidadBeneficiaria())
                .orElseThrow(() -> {
                    logger.warn("Foto no encontrada: idFoto={}, entidadId={}", idFoto, entidad.getIdEntidadBeneficiaria());
                    return new ResponseStatusException(HttpStatus.NOT_FOUND);
                });
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(foto.getContentType())).body(foto.getContenido());
    }

    private EntidadBeneficiaria titular(Jwt jwt) {
        String claim = jwt.getClaimAsString("entidad_beneficiaria_id");
        if (claim == null) {
            logger.warn("JWT sin claim entidad_beneficiaria_id (sub={})", jwt.getSubject());
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        EntidadBeneficiaria entidad = entidades.find(Long.valueOf(claim));
        if (entidad == null || entidad.getDatosDeEntidad() == null) {
            logger.warn("Entidad beneficiaria inexistente o sin datos para entidadId={}", claim);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return entidad;
    }

    private DonacionSegmentada segmentoPropio(EntidadBeneficiaria entidad, Long idDonacion, Long idSegmento) {
        segmentos.bloquear(idSegmento).orElseThrow(() -> {
            logger.warn("No se encontró segmento para bloquear: idSegmento={}", idSegmento);
            return new ResponseStatusException(HttpStatus.NOT_FOUND);
        });
        Donacion donacion = donaciones.findById(idDonacion)
                .orElseThrow(() -> {
                    logger.warn("No se encontró donación: idDonacion={}", idDonacion);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND);
                });
        return donacion.getDonacionesSegmentadas().stream()
                .filter(s -> idSegmento.equals(s.getId())
                        && entidad.getDatosDeEntidad().getId().equals(s.getEntidadBeneficiariaAsignadaId()))
                .findFirst()
                .orElseThrow(() -> {
                    logger.warn("Segmento idSegmento={} no pertenece a idDonacion={} o a entidadId={}",
                            idSegmento, idDonacion, entidad.getIdEntidadBeneficiaria());
                    return new ResponseStatusException(HttpStatus.NOT_FOUND);
                });
    }

    private void validarLlegada(DonacionSegmentada segmento) {
        if (segmento.getRutaLogisticaId() != null && segmento.getLlegadaLogistica() == null) {
            logger.warn("Llegada logística aún no registrada para idSegmento={}, rutaLogisticaId={}",
                    segmento.getId(), segmento.getRutaLogisticaId());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La llegada todavía no fue registrada.");
        }
    }

    private Segmento segmento(DonacionSegmentada s, List<Long> idsFotos) {
        var sub = s.getSubCategoria();
        var comprobante = s.getComprobanteRecepcionDonacion();
        return new Segmento(s.getId(), s.getEstado().getNombre(),
                sub != null && sub.getCategoria() != null ? sub.getCategoria().name() : null,
                sub != null ? sub.getDescripcion() : null,
                s.getCantidad(),
                sub != null && sub.getUnidad() != null ? sub.getUnidad().name() : null,
                s.getHistorial().stream().sorted(Comparator.comparing(EventoTrazabilidad::getFecha))
                        .map(e -> new Evento(e.getEstadoNuevo().getNombre(), e.getFecha(), e.getDescripcion())).toList(),
                comprobante == null ? null : new Comprobante(comprobante.getId(), comprobante.getFechaEntrega(),
                        comprobante.getDetallesLogistica()),
                idsFotos, s.getRutaLogisticaId() == null || s.getLlegadaLogistica() != null);
    }

    public record DonacionRecibida(Long id, String descripcion, Date fechaIngreso, String donante, List<Segmento> segmentos) {}
    public record Segmento(Long id, String estado, String categoria, String subcategoria, int cantidad, String unidad,
                           List<Evento> eventos, Comprobante comprobante, List<Long> fotos, boolean puedeConfirmarRecepcion) {}
    public record Evento(String estado, LocalDateTime fecha, String descripcion) {}
    public record Comprobante(String id, LocalDateTime fechaEntrega, String detalles) {}
}