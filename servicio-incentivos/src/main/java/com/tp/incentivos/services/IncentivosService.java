package com.tp.incentivos.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.domain.incentivos.Insignia;
import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.commons.dtos.incentivos.EvaluacionMisionResponseDTO;
import com.tp.commons.dtos.incentivos.IndicadoresDonanteDTO;
import com.tp.commons.grpc.incentivos.*;
import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.incentivos.clients.InsigniasRestClient;
import com.tp.incentivos.domain.misiones.*;
import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import com.tp.incentivos.domain.proyecciones.EventoDonacionProcesado;
import com.tp.incentivos.domain.proyecciones.MetricasDonanteProyeccion;
import com.tp.incentivos.dtos.EntregaDonacionDTO;
import com.tp.incentivos.repositories.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class IncentivosService {

    private static final Logger logger = LoggerFactory.getLogger(IncentivosService.class);

    private final MisionRepository misionRepository;
    private final MisionCompletadaRepository misionCompletadaRepository;
    private final DonanteProyeccionRepository donanteProyeccionRepository;
    private final MetricasDonanteProyeccionRepository metricasProyeccionRepository;
    private final EventoDonacionProcesadoRepository eventoProcesadoRepository;
    private final InsigniasRestClient insigniasRestClient;
    private final NotificacionQueueClient notificacionQueueClient;
    private final ObjectMapper objectMapper;

    public IncentivosService(
            MisionRepository misionRepository,
            MisionCompletadaRepository misionCompletadaRepository,
            DonanteProyeccionRepository donanteProyeccionRepository,
            MetricasDonanteProyeccionRepository metricasProyeccionRepository,
            EventoDonacionProcesadoRepository eventoProcesadoRepository,
            InsigniasRestClient insigniasRestClient,
            NotificacionQueueClient notificacionQueueClient,
            ObjectMapper objectMapper) {
        this.misionRepository = misionRepository;
        this.misionCompletadaRepository = misionCompletadaRepository;
        this.donanteProyeccionRepository = donanteProyeccionRepository;
        this.metricasProyeccionRepository = metricasProyeccionRepository;
        this.eventoProcesadoRepository = eventoProcesadoRepository;
        this.insigniasRestClient = insigniasRestClient;
        this.notificacionQueueClient = notificacionQueueClient;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EvaluacionMisionResponseDTO procesarEventoDonacion(EvaluarEventoDonacionRequest request) {
        String eventId = request.getEventId();
        Optional<EventoDonacionProcesado> existente = eventoProcesadoRepository.findByEventId(eventId);
        if (existente.isPresent()) {
            return recuperarYCompletarPendientes(existente.get());
        }

        DonanteProyeccion donante = donanteProyeccionRepository.findById(request.getDonanteId())
                .orElseGet(() -> DonanteProyeccion.builder()
                        .donanteId(request.getDonanteId())
                        .nivel(Nivel.COLABORADOR)
                        .misionActualId(obtenerMisionInicialId())
                        .progreso(0.0)
                        .build());

        if (!request.getNombreDonante().isBlank()) {
            donante.setNombreDonante(request.getNombreDonante());
        }
        if (request.hasContacto()) {
            actualizarContacto(donante, request.getContacto());
        }

        if (request.getTipoEvento() == TipoEventoDonacionProto.DONACION_REGISTRADA
                && !request.getFechaEvento().isBlank()) {
            LocalDate fechaEvento = LocalDate.parse(request.getFechaEvento());
            if (donante.getFechaUltimaDonacion() == null || donante.getFechaUltimaDonacion().isBefore(fechaEvento)) {
                donante.setFechaUltimaDonacion(fechaEvento);
            }
        }

        IndicadoresDonanteDTO indicadores = IndicadoresDonanteDTO.builder()
                .cantidadBienesTotal(request.getIndicadores().getCantidadBienesTotal())
                .cantidadCategoriasUnicas(request.getIndicadores().getCantidadCategoriasUnicas())
                .mesesConsecutivosRacha(request.getIndicadores().getMesesConsecutivosRacha())
                .cantidadDonacionesEntregadas(request.getIndicadores().getCantidadDonacionesEntregadas())
                .build();

        EntregaDonacionDTO dtoCompat = new EntregaDonacionDTO();
        dtoCompat.setDonanteId(request.getDonanteId());
        dtoCompat.setDonacionSegmentadaId(request.hasDonacionSegmentadaId() ? request.getDonacionSegmentadaId() : 0L);
        dtoCompat.setNombreDonante(donante.getNombreDonante());
        dtoCompat.setCategoriaDonante(donante.getNivel());
        dtoCompat.setUltimaMisionId(donante.getMisionActualId());
        dtoCompat.setProgreso(donante.getProgreso());

        EvaluacionMisionResponseDTO resultado = evaluarMisionSegunEvento(
                donante, request.getTipoEvento(), dtoCompat, indicadores);

        donante.setProgreso(resultado.getNuevoProgreso() != null ? resultado.getNuevoProgreso() : 0.0);
        donante.setMisionActualId(resultado.getSiguienteMisionId());
        if (resultado.isSubioDeCategoria() && resultado.getNuevoNivel() != null) {
            donante.setNivel(resultado.getNuevoNivel());
        }
        donanteProyeccionRepository.save(donante);

        EventoDonacionProcesado registro = EventoDonacionProcesado.builder()
                .eventId(eventId)
                .tipoEvento(request.getTipoEvento().name())
                .donanteId(request.getDonanteId())
                .fechaProcesamiento(LocalDateTime.now())
                .misionCumplida(resultado.isMisionCumplida())
                .nuevoProgreso(donante.getProgreso())
                .siguienteMisionId(resultado.getSiguienteMisionId())
                .subioDeCategoria(resultado.isSubioDeCategoria())
                .nuevoNivel(resultado.getNuevoNivel())
                .insigniaTitulo(resultado.getInsigniaGanada() != null ? resultado.getInsigniaGanada().getTitulo() : null)
                .insigniaDescripcion(resultado.getInsigniaGanada() != null ? resultado.getInsigniaGanada().getDescripcion() : null)
                .notificacionDespachada(!resultado.isMisionCumplida())
                .n8nPublicado(!resultado.isMisionCumplida())
                .build();

        try {
            registro = eventoProcesadoRepository.saveAndFlush(registro);
        } catch (DataIntegrityViolationException concurrent) {
            return eventoProcesadoRepository.findByEventId(eventId)
                    .map(this::recuperarYCompletarPendientes)
                    .orElse(resultado);
        }

        if (resultado.isMisionCumplida()) {
            despacharEfectosExternos(donante, registro);
        }

        return resultado;
    }

    private EvaluacionMisionResponseDTO evaluarMisionSegunEvento(
            DonanteProyeccion donante,
            TipoEventoDonacionProto tipoEvento,
            EntregaDonacionDTO dto,
            IndicadoresDonanteDTO indicadores) {
        if (donante.getMisionActualId() == null) {
            return EvaluacionMisionResponseDTO.builder()
                    .misionCumplida(false)
                    .nuevoProgreso(donante.getProgreso())
                    .siguienteMisionId(null)
                    .build();
        }

        Nivel nivelActual = donante.getNivel() != null ? donante.getNivel() : Nivel.COLABORADOR;
        Long misionId = donante.getMisionActualId();
        Mision misionActual = misionRepository.findById(nivelActual, misionId)
                .orElseThrow(() -> new RuntimeException("Misión no encontrada con ID: " + misionId + " para nivel: " + nivelActual));

        boolean aplicaEvento = switch (tipoEvento) {
            case DONACION_REGISTRADA -> (misionActual instanceof MisionRacha
                    || misionActual instanceof MisionCompletitud
                    || misionActual instanceof MisionHabilDonador);
            case ENTREGA_CONFIRMADA -> (misionActual instanceof MisionDonacionesExitosas
                    || misionActual instanceof MisionCompletitud
                    || misionActual instanceof MisionRacha);
            default -> false;
        };

        if (!aplicaEvento) {
            return EvaluacionMisionResponseDTO.builder()
                    .misionCumplida(false)
                    .nuevoProgreso(donante.getProgreso())
                    .siguienteMisionId(misionId)
                    .build();
        }

        boolean cumplida = misionActual.estaCumplida(dto, indicadores);
        if (cumplida) {
            misionCompletadaRepository.save(MisionCompletada.builder()
                    .donanteId(donante.getDonanteId())
                    .nombreDonante(donante.getNombreDonante())
                    .misionId(misionActual.getId() != null ? misionActual.getId() : misionId)
                    .tituloMision(misionActual.getTitulo())
                    .categoria(nivelActual)
                    .fechaCompletado(LocalDateTime.now())
                    .build());

            Long siguienteMisionId = misionRepository.findSiguiente(nivelActual, misionId)
                    .map(Mision::getId)
                    .orElse(null);

            boolean subioDeCategoria = false;
            Nivel nuevoNivel = nivelActual;
            if (siguienteMisionId == null && nivelActual.tieneSiguienteNivel()) {
                nuevoNivel = nivelActual.obtenerSiguienteNivel().orElse(nivelActual);
                siguienteMisionId = obtenerMisionInicialId();
                subioDeCategoria = true;
            }

            return EvaluacionMisionResponseDTO.builder()
                    .misionCumplida(true)
                    .nuevoProgreso(0.0)
                    .insigniaGanada(misionActual.getInsigniaAsociada())
                    .siguienteMisionId(siguienteMisionId)
                    .subioDeCategoria(subioDeCategoria)
                    .nuevoNivel(nuevoNivel)
                    .build();
        }

        double progresoActualizado = misionActual.calcularNuevoProgreso(dto, indicadores);
        return EvaluacionMisionResponseDTO.builder()
                .misionCumplida(false)
                .nuevoProgreso(progresoActualizado)
                .siguienteMisionId(misionId)
                .build();
    }

    private EvaluacionMisionResponseDTO recuperarYCompletarPendientes(EventoDonacionProcesado registro) {
        if (registro.isMisionCumplida() && (!registro.isNotificacionDespachada() || !registro.isN8nPublicado())) {
            donanteProyeccionRepository.findById(registro.getDonanteId())
                    .ifPresent(donante -> despacharEfectosExternos(donante, registro));
        }

        Insignia insignia = registro.getInsigniaTitulo() != null
                ? new Insignia(registro.getInsigniaTitulo(), registro.getInsigniaDescripcion(), null)
                : null;

        return EvaluacionMisionResponseDTO.builder()
                .misionCumplida(registro.isMisionCumplida())
                .nuevoProgreso(registro.getNuevoProgreso())
                .siguienteMisionId(registro.getSiguienteMisionId())
                .subioDeCategoria(registro.isSubioDeCategoria())
                .nuevoNivel(registro.getNuevoNivel())
                .insigniaGanada(insignia)
                .build();
    }

    private void despacharEfectosExternos(DonanteProyeccion donante, EventoDonacionProcesado registro) {
        if (!registro.isN8nPublicado()) {
            try {
                insigniasRestClient.notificarInsigniaObtenida(
                        donante.getNombreDonante(),
                        registro.getInsigniaTitulo(),
                        registro.getInsigniaDescripcion());
                registro.setN8nPublicado(true);
            } catch (Exception e) {
                logger.warn("No se pudo publicar en n8n para evento {}: {}", registro.getEventId(), e.getMessage());
            }
        }

        if (!registro.isNotificacionDespachada()) {
            try {
                notificarMisionCumplida(donante.getDonanteId(), registro.getInsigniaTitulo());
                if (registro.isSubioDeCategoria() && registro.getNuevoNivel() != null) {
                    notificarSubidaNivel(donante.getDonanteId(), registro.getNuevoNivel());
                }
                registro.setNotificacionDespachada(true);
            } catch (Exception e) {
                logger.warn("No se pudo despachar notificación para evento {}: {}", registro.getEventId(), e.getMessage());
            }
        }
        eventoProcesadoRepository.save(registro);
    }

    @Transactional
    public void actualizarDatosDonante(ActualizarDatosDonanteRequest request) {
        DonanteProyeccion donante = donanteProyeccionRepository.findById(request.getDonanteId())
                .orElseGet(() -> DonanteProyeccion.builder()
                        .donanteId(request.getDonanteId())
                        .nivel(Nivel.COLABORADOR)
                        .misionActualId(obtenerMisionInicialId())
                        .progreso(0.0)
                        .build());

        if (!request.getNombreDonante().isBlank()) {
            donante.setNombreDonante(request.getNombreDonante());
        }
        if (request.hasContacto()) {
            actualizarContacto(donante, request.getContacto());
        }
        donanteProyeccionRepository.save(donante);
    }

    @Transactional
    public void sincronizarMetricasDonante(SincronizarMetricasRequest request) {
        donanteProyeccionRepository.findById(request.getDonanteId())
                .orElseGet(() -> donanteProyeccionRepository.save(DonanteProyeccion.builder()
                        .donanteId(request.getDonanteId())
                        .nivel(Nivel.COLABORADOR)
                        .misionActualId(obtenerMisionInicialId())
                        .progreso(0.0)
                        .build()));

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("donanteId", request.getDonanteId());
            payload.put("totalDonacionesRegistradas", request.getTotalDonacionesRegistradas());
            payload.put("totalDonacionesExitosas", request.getTotalDonacionesExitosas());
            payload.put("entidadesAyudadasCount", request.getEntidadesAyudadasCount());
            payload.put("entidadesAyudadasIds", request.getEntidadesAyudadasIdsList());
            payload.put("donacionesMesActual", request.getDonacionesMesActual());
            payload.put("mesPeriodoActual", request.getMesPeriodoActual());
            payload.put("anioPeriodoActual", request.getAnioPeriodoActual());
            payload.put("comparacionesMensuales", request.getComparacionesMensualesList().stream()
                    .map(r -> Map.of("anio", r.getAnio(), "mes", r.getMes(), "cantidadDonaciones", r.getCantidadDonaciones()))
                    .toList());

            metricasProyeccionRepository.save(MetricasDonanteProyeccion.builder()
                    .donanteId(request.getDonanteId())
                    .payloadJson(objectMapper.writeValueAsString(payload))
                    .build());
        } catch (Exception e) {
            throw new RuntimeException("Error serializando métricas de donante " + request.getDonanteId(), e);
        }
    }

    private void actualizarContacto(DonanteProyeccion donante, ContactoDonanteProto contacto) {
        if (contacto.getMedio() != TipoNotificadorProto.TIPO_NOTIFICADOR_UNSPECIFIED) {
            donante.setMedioContacto(TipoNotificador.valueOf(contacto.getMedio().name()));
        }
        if (!contacto.getDestinatario().isBlank()) {
            donante.setDestinatarioContacto(contacto.getDestinatario());
        }
        if (contacto.getIdPersona() > 0) {
            donante.setIdPersona(contacto.getIdPersona());
        }
    }

    public EvaluacionMisionResponseDTO procesarNuevaEntrega(EntregaDonacionDTO dto) {
        EvaluarEventoDonacionRequest request = EvaluarEventoDonacionRequest.newBuilder()
                .setEventId("rest-entrega-" + dto.getDonacionSegmentadaId())
                .setTipoEvento(TipoEventoDonacionProto.ENTREGA_CONFIRMADA)
                .setDonanteId(dto.getDonanteId())
                .setDonacionSegmentadaId(dto.getDonacionSegmentadaId())
                .setFechaEvento(LocalDate.now().toString())
                .setNombreDonante(dto.getNombreDonante() != null ? dto.getNombreDonante() : "")
                .setIndicadores(IndicadoresDonanteProto.newBuilder().build())
                .build();
        return procesarEventoDonacion(request);
    }

    public void notificarMisionCumplida(Long donanteId, String tituloMision) {
        despacharNotificacion(donanteId,
                "¡Felicitaciones! Has completado con éxito la misión: " + tituloMision,
                "¡Nueva Insignia Desbloqueada!");
    }

    public void notificarSubidaNivel(Long donanteId, Nivel nuevoNivel) {
        despacharNotificacion(donanteId,
                "¡Increíble! Gracias a tu compromiso constante, has ascendido a la categoría: " + nuevoNivel,
                "¡Subiste de Nivel en DonaTrack!");
    }

    public void notificarRachaPerdida(Long donanteId) {
        despacharNotificacion(donanteId,
                "¡Tu racha de donaciones se ha perdido! No realizaste ninguna donación en los últimos 30 días. ¡Animate a volver a donar para comenzar una nueva racha!",
                "Racha de Donaciones Perdida");
    }

    public void notificarAdvertenciaRacha(Long donanteId, long diasRestantes) {
        despacharNotificacion(donanteId,
                "¡Atención! Te quedan " + diasRestantes + " días para mantener tu racha de donaciones. ¡No la pierdas, doná antes de que se termine el plazo!",
                "¡Tu Racha está en Peligro!");
    }

    private void despacharNotificacion(Long donanteId, String mensaje, String asunto) {
        DonanteProyeccion donante = donanteProyeccionRepository.findById(donanteId).orElse(null);
        if (donante == null || donante.getMedioContacto() == null || donante.getDestinatarioContacto() == null) {
            logger.warn("Donante ID {} sin medio configurado en proyección local. No se despacha: {}", donanteId, asunto);
            return;
        }
        notificacionQueueClient.notificar(
                donante.getMedioContacto(),
                donante.getDestinatarioContacto(),
                mensaje,
                asunto,
                donanteId);
    }

    private Long obtenerMisionInicialId() {
        return 1L;
    }
}
