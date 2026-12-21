package com.tp.donatrack.services;

import com.tp.donatrack.domain.asignacion.ResultadoMatchmaking;
import com.tp.donatrack.domain.asignacion.ServicioMatchmaking;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;

import com.tp.donatrack.domain.necesidad.NecesidadMaterial;
import com.tp.donatrack.dtos.EntidadRankingDTO;
import com.tp.donatrack.dtos.ResultadoMatchmakingDTO;

import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.EntidadBeneficiariaRepository;

import com.tp.donatrack.repositories.NecesidadRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servicio de aplicación que orquesta el matchmaking:
 * - Obtiene la donación segmentada y las entidades del repositorio.
 * - Delega al ServicioMatchmaking de dominio la ejecución de los algoritmos.
 * - Mapea el resultado a DTOs para la capa REST.
 * - Permite asignar una donación segmentada a la entidad elegida del ranking.
 */
@Service
public class MatchmakingService {

    private final DonacionRepository donacionRepository;
    private final EntidadBeneficiariaRepository entidadBeneficiariaRepository;
    private final NecesidadRepository necesidadRepository;
    private final ServicioMatchmaking servicioMatchmaking;
    private final TrazabilidadService trazabilidadService;

    public MatchmakingService(
            DonacionRepository donacionRepository,
            EntidadBeneficiariaRepository entidadBeneficiariaRepository,
            NecesidadRepository necesidadRepository,
            TrazabilidadService trazabilidadService) {
        this.trazabilidadService = trazabilidadService;
        this.donacionRepository = donacionRepository;
        this.entidadBeneficiariaRepository = entidadBeneficiariaRepository;
        this.necesidadRepository = necesidadRepository;
        this.servicioMatchmaking = new ServicioMatchmaking();
    }

    /**
     * Ejecuta el matchmaking para una donación segmentada específica.
     */
    public ResultadoMatchmakingDTO obtenerRanking(Long donacionSegmentadaId) {
        DonacionSegmentada segmentada = donacionRepository.findSegmentadaById(donacionSegmentadaId);
        if (segmentada == null) {
            throw new IllegalArgumentException("No se encontró la donación segmentada con ID: " + donacionSegmentadaId);
        }
        if (segmentada.getEstado() == null || !segmentada.getEstado().isEnDeposito()) {
            throw new IllegalStateException(
                    "Solo se puede ejecutar el matchmaking para donaciones en estado EN_DEPOSITO");
        }

        List<EntidadBeneficiaria> todasLasEntidades = entidadBeneficiariaRepository.findAll();
        var necesidadesPorEntidad = necesidadRepository
                .findByEntidadBeneficiariaIdIn(todasLasEntidades.stream()
                        .map(EntidadBeneficiaria::getIdEntidadBeneficiaria).toList())
                .stream()
                .collect(Collectors.groupingBy(NecesidadMaterial::getEntidadBeneficiariaId));
        todasLasEntidades.forEach(entidad -> entidad.setNececidades(new java.util.ArrayList<>(
                necesidadesPorEntidad.getOrDefault(entidad.getIdEntidadBeneficiaria(), List.of()))));

        ResultadoMatchmaking resultado = servicioMatchmaking.ejecutar(segmentada, todasLasEntidades);

        return mapearResultado(segmentada, resultado);
    }

    /**
     * Retorna el ranking para todas las donaciones en depósito de un donante.
     */
    public List<ResultadoMatchmakingDTO> obtenerRankingPorDonante(Long donanteId) {
        List<DonacionSegmentada> segmentadasEnDeposito = donacionRepository
                .findSegmentadasEnDepositoByDonanteId(donanteId);
        if (segmentadasEnDeposito.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se encontraron donaciones en depósito para el donante con ID: " + donanteId);
        }

        List<EntidadBeneficiaria> todasLasEntidades = entidadBeneficiariaRepository.findAll();

        return segmentadasEnDeposito.stream()
                .map(segmentada -> {
                    ResultadoMatchmaking resultado = servicioMatchmaking.ejecutar(segmentada, todasLasEntidades);
                    return mapearResultado(segmentada, resultado);
                })
                .collect(Collectors.toList());
    }

    /**
     * Asigna una donación segmentada a la entidad beneficiaria elegida del ranking.
     */
    public void asignarDonacion(Long donacionSegmentadaId, Long entidadBeneficiariaId) {
        DonacionSegmentada segmentada = donacionRepository.findSegmentadaById(donacionSegmentadaId);
        if (segmentada == null) {
            throw new IllegalArgumentException("No se encontró la donación segmentada con ID: " + donacionSegmentadaId);
        }
        if (segmentada.getEstado() == null || !segmentada.getEstado().isEnDeposito()) {
            throw new IllegalStateException("Solo se pueden asignar donaciones en estado EN_DEPOSITO");
        }

        EntidadBeneficiaria entidad = entidadBeneficiariaRepository.find(entidadBeneficiariaId);
        if (entidad == null) {
            throw new IllegalArgumentException(
                    "No se encontró la entidad beneficiaria con ID: " + entidadBeneficiariaId);
        }

        // Cargar las necesidades de la entidad (al estar @Transient en la entidad no se cargan solas)
        List<NecesidadMaterial> necesidades = necesidadRepository.findByEntidadBeneficiariaId(entidad.getIdEntidadBeneficiaria());
        entidad.setNececidades(necesidades);

        segmentada.asignar(entidad, "Administrador");

        // Persistir el cambio de estado de la donación y de la necesidad satisfecha
        Donacion donacion = donacionRepository.findDonacionByDonacionesSegmentadaId(donacionSegmentadaId);
        if (donacion != null) {
            donacionRepository.save(donacion);
        }
        necesidadRepository.saveAll(necesidades);

        trazabilidadService.notificarAsignacion(donacion, segmentada, entidad);
    }

    private ResultadoMatchmakingDTO mapearResultado(DonacionSegmentada segmentada, ResultadoMatchmaking resultado) {
        return ResultadoMatchmakingDTO.builder()
                .donacionSegmentadaId(Math.toIntExact(segmentada.getId()))
                .subCategoria(segmentada.getSubCategoria() != null ? segmentada.getSubCategoria().getDescripcion()
                        : "Sin Categoría")
                .cantidadBienes(segmentada.getCantidad())
                .coincidencias(mapearEntidades(resultado.getCoincidencias()))
                .rankingCompatibilidad(mapearEntidades(resultado.getResultadoCompatibilidad()))
                .rankingSubAtendidos(mapearEntidades(resultado.getResultadoSubAtendidos()))
                .entidadesPropuestas(mapearEntidades(resultado.getEntidadesPropuestas()))
                .huboCoincidencias(resultado.isHuboCoincidencias())
                .build();
    }

    private List<EntidadRankingDTO> mapearEntidades(List<EntidadBeneficiaria> entidades) {
        return entidades.stream()
                .map(e -> EntidadRankingDTO.builder()
                        // Id de la entidad (no de la persona jurídica): es el que espera asignarDonacion.
                        .id(e.getIdEntidadBeneficiaria())
                        .razonSocial(
                                e.getDatosDeEntidad() != null ? e.getDatosDeEntidad().getRazonSocial() : "Sin nombre")
                        .cantNecesidadesActivas(e.getCantNececidadesActivas())
                        .build())
                .collect(Collectors.toList());
    }
}
