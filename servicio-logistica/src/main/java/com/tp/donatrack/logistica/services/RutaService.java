package com.tp.donatrack.logistica.services;

import com.tp.commons.dtos.logistica.DonacionSegmentadaListaParaEntregarALogisticaDTO;
import com.tp.commons.dtos.logistica.EventoLogisticaDTO;
import com.tp.commons.dtos.logistica.TipoEventoLogistica;
import com.tp.donatrack.logistica.domain.*;
import com.tp.donatrack.logistica.domain.planificacion.Planificacion;
import com.tp.donatrack.logistica.dtos.ParadaConEnvios;
import com.tp.donatrack.logistica.dtos.RutaConEstado;
import com.tp.donatrack.logistica.repository.LogisticaEventRepository;
import com.tp.donatrack.logistica.repository.RutaRepository;
import com.tp.donatrack.logistica.clients.DonacionesQueueClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class RutaService {
    private static final Logger logger = LoggerFactory.getLogger(RutaService.class);

    private final LogisticaEventRepository eventRepository;
    private final RutaRepository rutaRepository;
    private final Planificacion planificacion;

    private final CamionService camionService;
    private final ChoferService choferService;
    private final EnviosService enviosService;
    private final DonacionesQueueClient donacionesQueueClient;

    public RutaService(
            LogisticaEventRepository eventRepository,
            RutaRepository rutaRepository,
            Planificacion planificacion,
            CamionService camionService,
            ChoferService choferService,
            @Lazy EnviosService enviosService,
            DonacionesQueueClient donacionesQueueClient
    ) {
        this.eventRepository = eventRepository;
        this.rutaRepository = rutaRepository;
        this.planificacion = planificacion;
        this.camionService = camionService;
        this.choferService = choferService;
        this.enviosService = enviosService;
        this.donacionesQueueClient = donacionesQueueClient;
    }

    public void planificarLote(List<DonacionSegmentadaListaParaEntregarALogisticaDTO> loteDonaciones) {
        if (loteDonaciones == null || loteDonaciones.isEmpty()) {
            logger.warn("Se recibió un lote de planificación vacío.");
            return;
        }

        List<Camion> camionesDisponibles = camionService.listarCamiones();
        List<Chofer> choferesDisponibles = choferService.listarChoferes();

        if (camionesDisponibles.isEmpty() || choferesDisponibles.isEmpty()) {
            logger.error("No se puede planificar: Faltan camiones o choferes en el sistema.");
            throw new IllegalStateException("No hay camiones o choferes registrados para armar las rutas.");
        }

        logger.info("Planificando {} donaciones..", loteDonaciones.size());

        List<Ruta> nuevasRutas = planificacion.planificar(
                loteDonaciones,
                camionesDisponibles,
                choferesDisponibles
        );

        for (Ruta ruta : nuevasRutas) {
            if (ruta.getParadas() != null) {
                for (Parada parada : ruta.getParadas()) {
                    parada.setRuta(ruta);
                    List<String> enviosIds = new ArrayList<>();

                    if (parada.getDonacionesSegmentadasIds() != null) {
                        for (Long donacionSegId : parada.getDonacionesSegmentadasIds()) {

                            Long entidadId = loteDonaciones.stream()
                                    .filter(dto -> dto.donacionSegmentadaId().equals(donacionSegId))
                                    .map(DonacionSegmentadaListaParaEntregarALogisticaDTO::entidadBeneficiariaId)
                                    .findFirst()
                                    .orElse(null);

                            Envio nuevoEnvio = new Envio();
                            nuevoEnvio.setDonacionSegmentadaId(donacionSegId);
                            nuevoEnvio.setEntidadBeneficiariaId(entidadId);
                            nuevoEnvio.setParada(parada);
                            nuevoEnvio.setEstado(EstadoEnvio.PENDIENTE);

                            Envio envioGuardado = enviosService.registrarEnvio(nuevoEnvio);
                            parada.agregarEnvio(envioGuardado);
                            enviosIds.add(envioGuardado.getId());
                        }
                    }
                    parada.setEnviosIds(enviosIds);
                }
            }
        }

        List<Ruta> rutasGuardadas = rutaRepository.saveAll(nuevasRutas);

        for (Ruta rutaGuardada : rutasGuardadas) {
            this.registrarRuta(rutaGuardada);
        }

        logger.info("Planificación finalizada. Se generaron exitosamente {} rutas.", rutasGuardadas.size());
    }

    public Ruta registrarRuta(Ruta ruta) {
        validarReferencias(ruta);
        ruta.setIniciada(false);

        if (ruta.getParadas() != null) {
            for (Parada parada : ruta.getParadas()) {
                if (parada.getEnviosIds() != null) {
                    for (String envioId : parada.getEnviosIds()) {
                        Envio envio = enviosService.buscarEnvioPorId(envioId);
                        if (envio == null) {
                            throw new IllegalArgumentException("No existe el envío indicado: " + envioId);
                        }
                        envio.setEstado(EstadoEnvio.ASIGNACION_REALIZADA);
                        envio.setRutaId(ruta.getId());
                        enviosService.registrarEnvio(envio);
                    }
                }
            }
        }

        return rutaRepository.save(ruta);
    }

    private void validarReferencias(Ruta ruta) {
        if (ruta.getCamionId() == null || camionService.buscarCamionPorId(ruta.getCamionId()) == null) {
            throw new IllegalArgumentException("El camión indicado no existe: " + ruta.getCamionId());
        }
        if (ruta.getChoferId() == null || choferService.buscarChoferPorId(ruta.getChoferId()) == null) {
            throw new IllegalArgumentException("El chofer indicado no existe: " + ruta.getChoferId());
        }
    }

    public void iniciarRuta(String rutaId) {
        Ruta ruta = buscarRutaPorId(rutaId);
        if (ruta == null) {
            throw new IllegalArgumentException("No se encontró la ruta con ID: " + rutaId);
        }

        ruta.iniciarRuta();

        String patente = "DESCONOCIDO";
        if (ruta.getCamionId() != null) {
            Camion camion = camionService.buscarCamionPorId(ruta.getCamionId());
            if (camion != null) {
                patente = camion.getPatente();
            }
        }

        if (ruta.getParadas() != null) {
            for (Parada parada : ruta.getParadas()) {
                if (parada.getEnviosIds() != null) {
                    for (String envioId : parada.getEnviosIds()) {
                        Envio envio = enviosService.buscarEnvioPorId(envioId);
                        if (envio != null) {
                            envio.setEstado(EstadoEnvio.EN_TRASLADO);
                            enviosService.registrarEnvio(envio);

                            EventoLogistica evento = EventoLogistica.builder()
                                    .tipoEvento("INICIO_RUTA")
                                    .donacionSegmentadaId(envio.getDonacionSegmentadaId())
                                    .entidadBeneficiariaId(envio.getEntidadBeneficiariaId())
                                    .timestamp(LocalDateTime.now())
                                    .detalles("Patente del camión: " + patente + ", Chofer ID: " + (ruta.getChoferId() != null ? ruta.getChoferId() : "N/A"))
                                    .build();

                            eventRepository.registrar(evento);

                            EventoLogisticaDTO dto = EventoLogisticaDTO.builder()
                                    .tipoEvento(TipoEventoLogistica.INICIO_RUTA)
                                    .donacionSegmentadaId(envio.getDonacionSegmentadaId())
                                    .entidadBeneficiariaId(envio.getEntidadBeneficiariaId())
                                    .timestamp(evento.getTimestamp())
                                    .detalles(evento.getDetalles())
                                    .build();
                            donacionesQueueClient.publicarEvento(dto);
                        }
                    }
                }
            }
        }

        rutaRepository.save(ruta);
    }

    @Transactional(readOnly = true)
    public List<Ruta> listarRutas() {
        return rutaRepository.findAllByOrderByFechaCreacionDesc();
    }

    @Transactional(readOnly = true)
    public Ruta buscarRutaPorId(String id) {
        if (id == null) return null;
        return rutaRepository.findById(id).orElse(null);
    }

    @Transactional
    public Optional<Envio> buscarEnvioPorSegmentada(Long id) {
        if (id == null) return Optional.empty();
        return enviosService.buscarEnvioPorSegmentada(id);
    }

    @Transactional(readOnly = true)
    public List<RutaConEstado> listarRutasConEstado(boolean soloHistorial) {
        List<Ruta> lista = listarRutas();
        Map<String, Envio> enviosPorId = enviosService.listarEnvios().stream()
                .collect(Collectors.toMap(Envio::getId, e -> e, (a, b) -> a));

        return lista.stream()
                .map(ruta -> {
                    List<ParadaConEnvios> paradas = (ruta.getParadas() == null ? List.<Parada>of() : ruta.getParadas())
                            .stream()
                            .map(p -> {
                                List<Envio> enviosParada = (p.getEnviosIds() == null ? List.<String>of() : p.getEnviosIds())
                                        .stream()
                                        .map(enviosPorId::get)
                                        .filter(Objects::nonNull)
                                        .toList();
                                return new ParadaConEnvios(p.getOrden(), p.getDireccion(), enviosParada);
                            })
                            .toList();
                    return new RutaConEstado(ruta, paradas);
                })
                .filter(rutaConEstado -> esRutaFinalizada(rutaConEstado) == soloHistorial)
                .toList();
    }


    private boolean esRutaFinalizada(RutaConEstado rutaConEstado) {
        List<Envio> envios = rutaConEstado.paradas().stream()
                .flatMap(p -> p.envios().stream())
                .toList();
        if (envios.isEmpty()) return false;
        return envios.stream().allMatch(e ->
                e.getEstado() == EstadoEnvio.ENTREGADA
                        || e.getEstado() == EstadoEnvio.NO_RECIBIDA
        );
    }
}
