package com.tp.donatrack.services;

import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.donatrack.domain.donacion.ComprobanteRecepcionDonacion;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;

import com.tp.donatrack.dtos.CrearEventoRequest;
import com.tp.donatrack.dtos.TrazaDonacionDTO;
import com.tp.donatrack.dtos.TrazaSegmentoDTO;

import com.tp.donatrack.repositories.ComprobanteRepository;
import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.DonanteRepository;
import com.tp.donatrack.repositories.EntidadBeneficiariaRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Servicio encargado de la trazabilidad de donaciones segmentadas
 * y del envío de notificaciones ante eventos de logística.
 */
@Service
@Transactional
public class TrazabilidadService {

    private static final Logger logger = LoggerFactory.getLogger(TrazabilidadService.class);

    private final DonacionRepository donacionRepository;
    private final DonanteRepository donanteRepository;
    private final ComprobanteRepository comprobanteRepository;
    private final EntidadBeneficiariaRepository entidadBeneficiariaRepository;
    private final NotificacionQueueClient notificacionRestClient;

    /** URL pública del servicio de donaciones para armar el link al comprobante. */
    @Value("${donatrack.comprobantes.base-url:http://localhost:8080}")
    private String comprobantesBaseUrl = "http://localhost:8080";

    public TrazabilidadService(
            DonacionRepository donacionRepository,
            DonanteRepository donanteRepository,
            EntidadBeneficiariaRepository entidadBeneficiariaRepository,
            NotificacionQueueClient notificacionQueueClient,
            ComprobanteRepository comprobanteRepository
    ) {
        this.comprobanteRepository = comprobanteRepository;
        this.donacionRepository = donacionRepository;
        this.donanteRepository = donanteRepository;
        this.entidadBeneficiariaRepository = entidadBeneficiariaRepository;
        this.notificacionRestClient = notificacionQueueClient;
    }

    private Donacion buscarDonacionPorId(Long id) {
        Donacion donacion = donacionRepository.findById(id).orElse(null);
        if (donacion == null) {
            throw new IllegalArgumentException("No se encontró la donación con ID: " + id);
        }
        return donacion;
    }

    private DonacionSegmentada buscarDonacionSegmentadaPorId(Long idDonacion, Long idSegmentada) {
        Donacion donacion = this.buscarDonacionPorId(idDonacion);
        return donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmentada))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No se encontró la el segmento de la donación con ID: " + idSegmentada));
    }

    public TrazaDonacionDTO trazabilizarDonacion(Long id) {
        Donacion donacion = this.buscarDonacionPorId(id);

        List<DonacionSegmentada> segmentos = donacion.getDonacionesSegmentadas();
        List<TrazaSegmentoDTO> trazabilidades = new ArrayList<>();
        for (DonacionSegmentada segmentada : segmentos) {
            trazabilidades.add(
                    TrazaSegmentoDTO.builder()
                            .id(segmentada.getId())
                            .eventos(segmentada.getHistorial())
                            .build());
        }
        return TrazaDonacionDTO.builder()
                .id(donacion.getId())
                .estado(donacion.getEstado())
                .segmentos(trazabilidades)
                .build();
    }

    public TrazaSegmentoDTO trazabilizarDonacionSegmentada(Long idDonacion, Long idSegmento) {
        DonacionSegmentada segmentada = buscarDonacionSegmentadaPorId(idDonacion, idSegmento);
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionarDonacion(
            Long idDonacion,
            Long idSegmento,
            CrearEventoRequest request) {
        DonacionSegmentada segmentada = buscarDonacionSegmentadaPorId(idDonacion, idSegmento);
        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), request.getNuevoEstado())) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }

        segmentada.transicionar(
                request.getNuevoEstado(),
                request.getActor(),
                request.getDescripcion());

        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionListaEntregar(
            Long idDonacion,
            Long idSegmento,
            String actor) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmento))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el segmento: " + idSegmento));

        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.LISTA_PARA_ENTREGAR)) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }
        segmentada.listarParaEntrega(actor);
        donacionRepository.save(donacion); // Persistir el cambio
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionSolicitarPlanificacion(
            Long idDonacion,
            Long idSegmento,
            String actor) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmento))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el segmento: " + idSegmento));

        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.EN_PLANIFICACION)) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }
        segmentada.solicitarPlanificacion(actor);
        donacionRepository.save(donacion);
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionEnTraslado(
            Long idDonacion,
            Long idSegmento,
            String actor) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmento))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el segmento: " + idSegmento));
        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.EN_TRASLADO)) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }
        segmentada.iniciarTraslado(actor);
        donacionRepository.save(donacion);
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionEntregaFallida(
            Long idDonacion,
            Long idSegmento,
            String actor,
            String justificacion) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmento))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el segmento: " + idSegmento));
        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.ENTREGA_FALLIDA)) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }
        segmentada.registrarEntregaFallida(actor, justificacion);
        donacionRepository.save(donacion);
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    public TrazaSegmentoDTO transicionMarcarVencida(
            Long idDonacion,
            Long idSegmento,
            String actor) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = donacion.getDonacionesSegmentadas().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idSegmento))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el segmento: " + idSegmento));
        segmentada.validarFlujoAnterior();
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.VENCIDA)) {
            throw new IllegalArgumentException("No es posible realizar esta transicion");
        }
        segmentada.marcarVencida(actor);
        donacionRepository.save(donacion);
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    /**
     * Permite a la entidad beneficiaria confirmar la recepción de una donación.
     * Transiciona el estado a ENTREGADA y envía notificación al donante y a la entidad.
     *
     * @param idSegmento  ID de la donación segmentada a recepcionar
     * @return traza actualizada del segmento
     */
    public TrazaSegmentoDTO recepcionarEntrega(Long idDonacion, Long idSegmento, LocalDateTime fechaEntrega, String detallesLogistica) {
        DonacionSegmentada segmentada = buscarDonacionSegmentadaPorId(idDonacion, idSegmento);
        segmentada.validarFlujoAnterior();
        return confirmarRecepcion(segmentada, fechaEntrega, detallesLogistica);
    }

    public TrazaSegmentoDTO confirmarRecepcion(DonacionSegmentada segmentada, LocalDateTime fechaEntrega, String detallesLogistica) {
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.ENTREGADA)) {
            throw new IllegalArgumentException("No es posible recepcionar esta donación en su estado actual: " + segmentada.getEstado());
        }
        segmentada.confirmarEntrega(segmentada.getEntidadBeneficiariaAsignadaId());

        Donacion donacion = buscarDonacionPorDonacionSegmentada(segmentada);
        EntidadBeneficiaria entidad = entidadAsignada(segmentada);

        String nombreDonante = (donacion != null && donacion.getDonante() != null)
                ? donacion.getDonante().getNombreCompleto()
                : "Anónimo";

        String nombreEntidad = (entidad != null && entidad.getDatosDeEntidad() != null)
                ? entidad.getDatosDeEntidad().getRazonSocial()
                : "Entidad Desconocida";

        ComprobanteRecepcionDonacion comprobante = ComprobanteRecepcionDonacion.builder()
                .donacionSegmentadaId(segmentada.getId())
                .nombreDonante(nombreDonante)
                .nombreEntidad(nombreEntidad)
                .fechaEntrega(fechaEntrega != null ? fechaEntrega : LocalDateTime.now())
                .detallesLogistica(detallesLogistica != null ? detallesLogistica : "Pendiente de sincronizar")
                .build();

        comprobante.generarId();
        comprobanteRepository.save(comprobante);

        segmentada.setComprobanteRecepcionDonacion(comprobante);

        if (donacion != null) {
            donacionRepository.save(donacion);
        }

        if (donacion != null && donacion.getDonante() != null) {
            notificarEntregaExitosa(donacion, segmentada, comprobante.getId());
        }

        return TrazaSegmentoDTO.builder()
                .id(segmentada.getId())
                .eventos(segmentada.getHistorial())
                .build();
    }
    /**
     * Notifica al donante y a la entidad beneficiaria que la donación inició la ruta de entrega.
     * Invocado desde el polling de logística al detectar un evento INICIO_RUTA.
     *
     * @param segmentada la donación segmentada que pasó a EN_TRASLADO
     */
    public void notificarInicioDeRuta(DonacionSegmentada segmentada) {
        Donacion donacion = buscarDonacionPorDonacionSegmentada(segmentada);
        if (donacion == null) return;

        String categoria = segmentada.getSubCategoria() != null
                ? segmentada.getSubCategoria().getDescripcion()
                : "donación";

        if (donacion.getDonante() != null) {
            Donante donante = donacion.getDonante();
            String contacto = donante.getPersona().getContactoPredeterminado();
            TipoNotificador medio = donante.getPersona().getTipoNotificadorPreferido();

            if (contacto != null) {
                String asunto = "Tu donación está en camino";
                String mensaje = String.format(
                        "Hola %s, tu donación de %s ya inició la ruta de entrega hacia la entidad beneficiaria. ¡Gracias por tu generosidad!",
                        donante.getNombreCompleto(), categoria);
                enviarNotificacionSegura(medio, contacto, mensaje, asunto, donante.getPersona().getId());
            }
        }

        if (segmentada.getEntidadBeneficiariaAsignadaId() != null) {
            EntidadBeneficiaria entidad = entidadBeneficiariaRepository.find(segmentada.getEntidadBeneficiariaAsignadaId());
            if (entidad != null && entidad.getDatosDeEntidad() != null) {
                String contactoEntidad = entidad.getDatosDeEntidad().getContactoPredeterminado();
                TipoNotificador medioEntidad = entidad.getDatosDeEntidad().getTipoNotificadorPreferido();

                if (contactoEntidad != null) {
                    String asunto = "Una donación está en camino hacia tu entidad";
                    String mensaje = String.format(
                            "La donación de %s ya se encuentra en traslado hacia tu ubicación. Preparate para recibirla.",
                            categoria);
                    enviarNotificacionSegura(medioEntidad, contactoEntidad, mensaje, asunto, entidad.getDatosDeEntidad().getId());
                }
            }
        }
    }

    /**
     * Notifica al donante y a la entidad beneficiaria que la entrega no pudo completarse.
     * Invocado desde el polling de logística al detectar un evento ENTREGA_FALLIDA.
     *
     * @param segmentada   la donación segmentada con entrega fallida
     * @param justificacion motivo por el cual no se pudo entregar
     */
    public void notificarEntregaNoSatisfactoria(DonacionSegmentada segmentada, String justificacion) {
        if (segmentada == null) {
            logger.warn("[NOTIF-FALLIDA] ABORTA: segmentada == null");
            return;
        }

        String categoria = segmentada.getSubCategoria() != null
                ? segmentada.getSubCategoria().getDescripcion()
                : "donación";

        if (segmentada.getDonanteId() != null) {
            Donante donante = donanteRepository.findById(segmentada.getDonanteId()).orElse(null);
            if (donante != null && donante.getPersona() != null) {
                String contacto = donante.getPersona().getContactoPredeterminado();
                TipoNotificador medio = donante.getPersona().getTipoNotificadorPreferido();

                if (contacto != null) {
                    String asunto = "Hubo un problema con la entrega de tu donación";
                    String mensaje = String.format(
                            "Hola %s, lamentamos informarte que la entrega de tu donación de %s no pudo completarse. Motivo: %s. La donación fue devuelta al depósito.",
                            donante.getNombreCompleto(), categoria, justificacion);
                    enviarNotificacionSegura(medio, contacto, mensaje, asunto, donante.getPersona().getId());
                } else {
                    logger.warn("[NOTIF-FALLIDA] SKIP DONANTE: contacto == null (donanteId={})", segmentada.getDonanteId());
                }
            } else {
                logger.warn("[NOTIF-FALLIDA] SKIP DONANTE: no encontrado (donanteId={})", segmentada.getDonanteId());
            }
        } else {
            logger.warn("[NOTIF-FALLIDA] SKIP DONANTE: segmentada.donanteId == null (segmentadaId={})", segmentada.getId());
        }

        Long personaJuridicaId = segmentada.getEntidadBeneficiariaAsignadaId();
        if (personaJuridicaId != null) {
            EntidadBeneficiaria entidad = entidadBeneficiariaRepository
                    .findByDatosDeEntidadId(personaJuridicaId)
                    .orElse(null);

            if (entidad != null && entidad.getDatosDeEntidad() != null) {
                String contactoEntidad = entidad.getDatosDeEntidad().getContactoPredeterminado();
                TipoNotificador medioEntidad = entidad.getDatosDeEntidad().getTipoNotificadorPreferido();

                if (contactoEntidad != null) {
                    String asunto = "La entrega no pudo completarse";
                    String mensaje = String.format(
                            "La donación de %s no pudo ser entregada. Motivo: %s. Se intentará realizar una nueva entrega próximamente.",
                            categoria, justificacion);
                    enviarNotificacionSegura(medioEntidad, contactoEntidad, mensaje, asunto, entidad.getDatosDeEntidad().getId());
                } else {
                    logger.warn("[NOTIF-FALLIDA] SKIP ENTIDAD: contacto == null (personaJuridicaId={})", personaJuridicaId);
                }
            } else {
                logger.warn("[NOTIF-FALLIDA] SKIP ENTIDAD: no encontrada por datosDeEntidad.id={}", personaJuridicaId);
            }
        } else {
            logger.warn("[NOTIF-FALLIDA] SKIP ENTIDAD: entidadBeneficiariaAsignadaId == null (segmentadaId={})", segmentada.getId());
        }
    }

    /**
     * Notifica al donante y a la entidad beneficiaria que la entrega fue exitosa.
     * Invocado desde recepcionarEntrega cuando la entidad confirma la recepción.
     */
    private void notificarEntregaExitosa(Donacion donacion, DonacionSegmentada segmentada, String comprobanteId) {
        String categoria = segmentada.getSubCategoria() != null
                ? segmentada.getSubCategoria().getDescripcion()
                : "donación";

        String urlComprobante = comprobantesBaseUrl + "/api/comprobantes/" + comprobanteId;

        if (donacion.getDonante() != null) {
            Donante donante = donacion.getDonante();
            String contacto = donante.getPersona().getContactoPredeterminado();
            TipoNotificador medio = donante.getPersona().getTipoNotificadorPreferido();

            if (contacto != null) {
                String asunto = "¡Tu donación fue entregada con éxito!";
                String mensaje = String.format(
                        "Hola %s, tu donación de %s fue entregada exitosamente a la entidad beneficiaria. " +
                                "Podés ver tu comprobante de entrega digital aquí: %s",
                        donante.getNombreCompleto(), categoria, urlComprobante);

                enviarNotificacionSegura(medio, contacto, mensaje, asunto, donante.getPersona().getId());
            }
        }
        if (segmentada.getEntidadBeneficiariaAsignadaId() != null) {
            EntidadBeneficiaria entidad = entidadAsignada(segmentada);
            if (entidad != null && entidad.getDatosDeEntidad() != null) {
                String contactoEntidad = entidad.getDatosDeEntidad().getContactoPredeterminado();
                TipoNotificador medioEntidad = entidad.getDatosDeEntidad().getTipoNotificadorPreferido();

                if (contactoEntidad != null) {
                    String asunto = "Entrega recibida exitosamente";
                    String mensaje = String.format(
                            "La donación de %s fue entregada y confirmada en tu entidad. " +
                                    "Podés acceder al comprobante de la logística aquí: %s",
                            categoria, urlComprobante);

                    enviarNotificacionSegura(medioEntidad, contactoEntidad, mensaje, asunto, entidad.getDatosDeEntidad().getId());
                }
            }
        }
    }

    private EntidadBeneficiaria entidadAsignada(DonacionSegmentada segmento) {
        Long id = segmento.getEntidadBeneficiariaAsignadaId();
        if (id == null) return null;
        return entidadBeneficiariaRepository.findAllByDatosDeEntidadIdIn(List.of(id))
                .stream()
                .findFirst()
                .orElse(null);
    }
    /**
     * La entidad informa que no recibió una donación en traslado. Queda en NO_RECIBIDA
     * para que administración revise el caso, y se avisa al donante.
     */
    public TrazaSegmentoDTO reportarNoRecibida(Long idDonacion, Long idSegmento, String actor, String motivo) {
        Donacion donacion = buscarDonacionPorId(idDonacion);
        DonacionSegmentada segmentada = buscarDonacionSegmentadaPorId(idDonacion, idSegmento);
        if (!segmentada.transicionPosible(segmentada.getEstado(), EstadoDonacionSegmentada.NO_RECIBIDA)) {
            throw new IllegalArgumentException("Solo se puede informar como no recibida una donación en traslado.");
        }
        segmentada.reportarNoRecibida(actor, motivo);
        donacionRepository.save(donacion);

        if (donacion.getDonante() != null) {
            Donante donante = donacion.getDonante();
            String contacto = donante.getPersona().getContactoPredeterminado();
            if (contacto != null) {
                String categoria = segmentada.getSubCategoria() != null
                        ? segmentada.getSubCategoria().getDescripcion() : "donación";
                String mensaje = String.format(
                        "Hola %s, la entidad informó que todavía no recibió tu donación de %s. Administración está revisando el caso.",
                        donante.getNombreCompleto(), categoria);
                enviarNotificacionSegura(donante.getPersona().getTipoNotificadorPreferido(), contacto, mensaje,
                        "Estamos revisando la entrega de tu donación", donante.getPersona().getId());
            }
        }
        return TrazaSegmentoDTO.builder().id(idSegmento).eventos(segmentada.getHistorial()).build();
    }

    /**
     * Notifica al donante y a la entidad beneficiaria que la donación fue asignada.
     * Invocado desde MatchmakingService cuando administración confirma la entidad.
     */
    public void notificarAsignacion(Donacion donacion, DonacionSegmentada segmentada, EntidadBeneficiaria entidad) {
        String categoria = segmentada.getSubCategoria() != null
                ? segmentada.getSubCategoria().getDescripcion()
                : "donación";
        String razonSocial = entidad.getDatosDeEntidad() != null
                ? entidad.getDatosDeEntidad().getRazonSocial()
                : "una entidad beneficiaria";

        if (donacion != null && donacion.getDonante() != null) {
            Donante donante = donacion.getDonante();
            String contacto = donante.getPersona().getContactoPredeterminado();
            if (contacto != null) {
                String mensaje = String.format(
                        "Hola %s, tu donación de %s fue asignada a %s. Te avisaremos cuando salga hacia su destino.",
                        donante.getNombreCompleto(), categoria, razonSocial);
                enviarNotificacionSegura(donante.getPersona().getTipoNotificadorPreferido(), contacto, mensaje,
                        "Tu donación ya tiene destino", donante.getPersona().getId());
            }
        }

        if (entidad.getDatosDeEntidad() != null) {
            String contactoEntidad = entidad.getDatosDeEntidad().getContactoPredeterminado();
            if (contactoEntidad != null) {
                String mensaje = String.format(
                        "Se asignó a %s una donación de %s (%d unidades). Podés seguir su estado en DonaTrack, sección Donaciones recibidas.",
                        razonSocial, categoria, segmentada.getCantidad());
                enviarNotificacionSegura(entidad.getDatosDeEntidad().getTipoNotificadorPreferido(), contactoEntidad,
                        mensaje, "Tu entidad recibió una donación", entidad.getDatosDeEntidad().getId());
            }
        }
    }

    /**
     * Busca la donación padre que contiene una donación segmentada dada.
     */
    private Donacion buscarDonacionPorDonacionSegmentada(DonacionSegmentada segmentada) {
        return donacionRepository.findAll().stream()
                .filter(d -> d.getDonacionesSegmentadas().contains(segmentada))
                .findFirst()
                .orElse(null);
    }

    /**
     * Envía una notificación de forma segura (fire-and-forget).
     * Si falla el envío, loguea el error pero no interrumpe la operación en curso.
     */
    private void enviarNotificacionSegura(TipoNotificador medio, String contacto, String mensaje, String asunto, Long personaId) {
        try {
            notificacionRestClient.notificar(medio, contacto, mensaje, asunto, personaId);
        } catch (Exception e) {
            logger.error("Error al enviar notificación a persona {}: {}", personaId, e.getMessage());
        }
    }

}
