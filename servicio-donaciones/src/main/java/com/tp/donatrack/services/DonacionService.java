package com.tp.donatrack.services;

import com.tp.commons.dtos.PaginaResponse;
import com.tp.commons.dtos.incentivos.IndicadoresDonanteDTO;
import com.tp.commons.grpc.incentivos.EvaluarEventoDonacionRequest;
import com.tp.commons.grpc.incentivos.IndicadoresDonanteProto;
import com.tp.commons.grpc.incentivos.TipoEventoDonacionProto;
import com.tp.donatrack.clients.IncentivosGrpcClient;

import com.tp.donatrack.domain.donacion.*;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.dtos.CrearDonacionRequest;
import com.tp.donatrack.dtos.DonacionEntregadaEventDTO;
import com.tp.donatrack.dtos.DonacionHistorialDTO;
import com.tp.donatrack.dtos.DonacionSegmentadaHistorialDTO;
import com.tp.donatrack.repositories.DonacionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class DonacionService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(DonacionService.class);

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private IncentivosGrpcClient incentivosGrpcClient;

    private final DonacionRepository donacionRepository;
    private final DonanteService donanteService;
    private final EntidadBeneficiariaService entidadBeneficiariaService;
    private final DonacionEventPublisher eventPublisher;

    public DonacionService(
            DonacionRepository donacionRepository,
            DonanteService donanteService,
            EntidadBeneficiariaService entidadBeneficiariaService,
            DonacionEventPublisher eventPublisher) {
        this.donacionRepository = donacionRepository;
        this.donanteService = donanteService;
        this.entidadBeneficiariaService = entidadBeneficiariaService;
        this.eventPublisher = eventPublisher;
    }

    public Donacion registrarDonacion(CrearDonacionRequest request) {
        Donante donante = donanteService.buscarDonantePorId(request.getDonanteId());
        if (donante == null) {
            throw new IllegalArgumentException("No se encontró el donante con ID: " + request.getDonanteId());
        }

        List<com.tp.donatrack.domain.bien.Bien> bienes = request.toDomainBienes();
        Donacion donacion = new Donacion(
                donante,
                request.getDescripcion(),
                new java.util.Date(),
                bienes);

        Donacion guardada = donacionRepository.save(donacion);
        evaluarDonacionRegistradaGrpc(donante, guardada);
        return guardada;
    }

    private void evaluarDonacionRegistradaGrpc(Donante donante, Donacion donacion) {
        if (incentivosGrpcClient == null || donante == null || donacion == null) return;
        try {
            var primeraSegmentada = donacion.getDonacionesSegmentadas().isEmpty()
                    ? null
                    : donacion.getDonacionesSegmentadas().get(0);
            IndicadoresDonanteDTO ind = donanteService.calcularIndicadores(
                    donante.getId(),
                    primeraSegmentada,
                    List.of("CANTIDAD_BIENES", "MESES_CONSECUTIVOS", "CATEGORIAS_DISTINTAS", "ENTREGAS_EXITOSAS_TOTALES"));

            int totalBienesDonacion = (donacion.getBienes() != null && !donacion.getBienes().isEmpty())
                    ? donacion.getBienes().size()
                    : (ind.getCantidadBienesTotal() != null ? ind.getCantidadBienesTotal() : 0);

            EvaluarEventoDonacionRequest req = EvaluarEventoDonacionRequest.newBuilder()
                    .setEventId("donacion-reg-" + donacion.getId())
                    .setTipoEvento(TipoEventoDonacionProto.DONACION_REGISTRADA)
                    .setDonanteId(donante.getId())
                    .setDonacionId(donacion.getId())
                    .setFechaEvento(java.time.LocalDate.now().toString())
                    .setNombreDonante(donante.getNombreCompleto() != null ? donante.getNombreCompleto() : "")
                    .setIndicadores(IndicadoresDonanteProto.newBuilder()
                            .setCantidadBienesTotal(totalBienesDonacion)
                            .setCantidadCategoriasUnicas(ind.getCantidadCategoriasUnicas() != null ? ind.getCantidadCategoriasUnicas() : 0)
                            .setMesesConsecutivosRacha(ind.getMesesConsecutivosRacha() != null ? ind.getMesesConsecutivosRacha() : 0)
                            .setCantidadDonacionesEntregadas(ind.getCantidadDonacionesEntregadas() != null ? ind.getCantidadDonacionesEntregadas() : 0)
                            .build())
                    .build();

            var resp = incentivosGrpcClient.evaluarEventoDonacion(req);
            donanteService.aplicarEvaluacionMision(donante.getId(), resp);
            logger.info("[gRPC] EvaluarEventoDonacion tipo=DONACION_REGISTRADA donanteId={} misionCumplida={} progreso={}",
                    donante.getId(), resp.isMisionCumplida(), resp.getNuevoProgreso());
        } catch (Exception e) {
            logger.warn("[gRPC] Error en EvaluarEventoDonacion DONACION_REGISTRADA donanteId={}: {}",
                    donante.getId(), e.getMessage());
        }
    }

    /**
     * Confirma la entrega de una donación segmentada específica.
     * Utiliza la entidad beneficiaria que fue asignada durante el matchmaking.
     */
    public void registrarEntrega(Long donacionSegmentadaId) {
        DonacionSegmentada segmentada = donacionRepository
                .findSegmentadaById(donacionSegmentadaId);

        if (segmentada == null) {
            throw new IllegalArgumentException("No se encontró la donación segmentada con ID: " + donacionSegmentadaId);
        }

        if (segmentada.getEntidadBeneficiariaAsignadaId() == null) {
            throw new IllegalStateException(
                    "La donación segmentada no tiene una entidad beneficiaria asignada. Ejecute el matchmaking primero.");
        }

        segmentada.validarFlujoAnterior();
        Long donanteId = segmentada.getDonanteId();

        Donante donante = this.donanteService.buscarDonantePorId(donanteId);

        segmentada.confirmarEntrega(segmentada.getEntidadBeneficiariaAsignadaId());
        this.notificarEntrega(segmentada);

        this.donanteService.registrarEntregaEnPerfil(donanteId, segmentada);

        if (eventPublisher != null) {
            DonacionEntregadaEventDTO donacionEntregada = new DonacionEntregadaEventDTO();
            donacionEntregada.setDonacionSegmentadaId(segmentada.getId());
            donacionEntregada.setProgreso(donante.getPerfil().getProgreso());
            donacionEntregada.setDonanteId(donante.getPersona().getId());
            donacionEntregada.setUltimaMisionId(donante.getPerfil().getMisionActualId());
            donacionEntregada.setCategoriaDonante(donante.getPerfil().getNivelDonante());
            donacionEntregada.setNombreDonante(donante.getNombreCompleto());
            try {
                eventPublisher.publicar(new DonacionEntregadaEvent(donacionEntregada));
            } catch (RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger(DonacionService.class)
                        .warn("No se pudo evaluar la entrega del segmento {}", segmentada.getId(), error);
            }
        }
    }

    public void registrarEntregaFallida(Long donacionSegmentadaId, String motivo) {
        DonacionSegmentada segmentada = donacionRepository.findSegmentadaById(donacionSegmentadaId);
        if (segmentada == null) {
            throw new IllegalArgumentException("No se encontró la donación segmentada con ID: " + donacionSegmentadaId);
        }
        segmentada.validarFlujoAnterior();
        segmentada.registrarEntregaFallida("Sistema",
                motivo != null ? motivo : "Entrega fallida reportada por logística");
    }

    public List<DonacionHistorialDTO> obtenerTodas() {
        return donacionRepository.findAll().stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaginaResponse<DonacionHistorialDTO> listarTodas(int pagina, int tamanio) {
        int paginaIndexada = Math.max(1, pagina) - 1;
        int tamanioAcotado = Math.clamp(tamanio, 1, 100);

        Page<DonacionHistorialDTO> page = donacionRepository.findAll(
                PageRequest.of(paginaIndexada, tamanioAcotado, Sort.by(Sort.Direction.DESC, "id"))
        ).map(this::mapToDTO);

        return PaginaResponse.desde(page);
    }

    public DonacionHistorialDTO obtenerPorId(Long id) {
        Donacion donacion = donacionRepository.findById(id).orElse(null);
        if (donacion == null) {
            throw new IllegalArgumentException("No se encontró la donación con ID: " + id);
        }
        return mapToDTO(donacion);
    }

    private void notificarEntrega(DonacionSegmentada donacionSegmentada) {
        this.donanteService.notificarEntrega(donacionSegmentada.getDonanteId());
        this.entidadBeneficiariaService.notificarEntrega(donacionSegmentada.getEntidadBeneficiariaAsignadaId());
    }

    public DonacionHistorialDTO actualizarDonacion(Long id,
            com.tp.donatrack.dtos.ActualizarDonacionRequest request) {
        Donacion donacion = donacionRepository.findById(id).orElse(null);
        if (donacion == null) {
            throw new IllegalArgumentException("No se encontró la donación con ID: " + id);
        }
        if (request.getDescripcion() != null) {
            donacion.setDescripcion(request.getDescripcion());
        }
        donacionRepository.save(donacion);
        return mapToDTO(donacion);
    }

    public void eliminarDonacion(Long id) {
        Donacion donacion = donacionRepository.findById(id).orElse(null);
        if (donacion == null) {
            throw new IllegalArgumentException("No se encontró la donación con ID: " + id);
        }
        donacion.getDonacionesSegmentadas().forEach(DonacionSegmentada::validarFlujoAnterior);
        donacionRepository.delete(donacion);
    }

    public List<DonacionHistorialDTO> obtenerHistorialPorDonante(Long donanteId) {
        List<Donacion> donaciones = donacionRepository.findByDonanteId(donanteId);
        return donaciones.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaginaResponse<DonacionHistorialDTO> obtenerHistorialPorDonante(Long donanteId, int pagina, int tamanio) {
        int paginaIndexada = Math.max(1, pagina) - 1;
        int tamanioAcotado = Math.clamp(tamanio, 1, 100);

        Page<DonacionHistorialDTO> page = donacionRepository.findByDonanteId(
                donanteId,
                PageRequest.of(paginaIndexada, tamanioAcotado, Sort.by(Sort.Direction.DESC, "id"))
        ).map(this::mapToDTO);

        return PaginaResponse.desde(page);
    }

    private List<com.tp.donatrack.dtos.BienHistorialDTO> mapBienes(DonacionSegmentada segmento) {
        if (segmento.getBienes() == null) {
            return List.of();
        }
        return segmento.getBienes().stream()
                .map(bien -> {
                    var dto = com.tp.donatrack.dtos.BienHistorialDTO.builder()
                            .id(bien.getId())
                            .nombre(bien.getNombre())
                            .descripcion(bien.getDescripcion())
                            .foto(bien.getFoto());
                    if (bien instanceof com.tp.donatrack.domain.bien.BienPerecedero perecedero) {
                        dto.tipo("PERECEDERO").fechaVencimiento(perecedero.getFechaVencimiento());
                    } else if (bien instanceof com.tp.donatrack.domain.bien.BienDuradero duradero) {
                        dto.tipo("DURADERO")
                                .estadoBien(duradero.getEstado() == null ? null : duradero.getEstado().name());
                    }
                    return dto.build();
                })
                .collect(Collectors.toList());
    }

    private DonacionHistorialDTO mapToDTO(Donacion donacion) {
        List<DonacionSegmentadaHistorialDTO> segmentadas = donacion.getDonacionesSegmentadas().stream()
                .map(ds -> DonacionSegmentadaHistorialDTO.builder()
                        .id(ds.getId())
                        .subCategoria(ds.getSubCategoria() != null ? ds.getSubCategoria().getDescripcion()
                                : "Sin Categoría")
                        .categoria(ds.getCategoriaBien() != null ? ds.getCategoriaBien().name()
                                : (ds.getSubCategoria() != null && ds.getSubCategoria().getCategoria() != null ? ds.getSubCategoria().getCategoria().name() : null))
                        .cantidad(ds.getCantidad())
                        .estado(ds.getEstado())
                        .entidadBeneficiariaAsignadaId(ds.getEntidadBeneficiariaAsignadaId())
                        .entidadBeneficiariaNombre(ds.getEntidadBeneficiariaNombre())
                        .bienes(mapBienes(ds))
                        .build())
                .collect(Collectors.toList());

        return DonacionHistorialDTO.builder()
                .id(donacion.getId())
                .donanteId(donacion.getDonante() == null ? null : donacion.getDonante().getId())
                .donanteNombre(donacion.getDonante() == null ? null : donacion.getDonante().getNombreCompleto())
                .descripcion(donacion.getDescripcion())
                .fechaIngreso(donacion.getFechaIngreso())
                .estado(donacion.getEstado())
                .donacionesSegmentadas(segmentadas)
                .build();
    }

    public List<DonacionSegmentada> obtenerDonacionesSegmentadas(EstadoDonacionSegmentada estado, Integer limite){
        long limiteFinal = (limite != null) ? Math.min(limite, 100) : 100;
        return this.donacionRepository.findSegmentadasByEstado(estado,
                org.springframework.data.domain.PageRequest.of(0, (int) limiteFinal));
    }
}
