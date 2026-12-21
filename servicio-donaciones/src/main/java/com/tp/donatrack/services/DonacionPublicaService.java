package com.tp.donatrack.services;

import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.FotoEntrega;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;
import com.tp.donatrack.domain.persona.PersonaJuridica;
import com.tp.donatrack.domain.trazabilidad.EventoTrazabilidad;
import com.tp.donatrack.domain.ubicacion.Direccion;
import com.tp.donatrack.dtos.DonacionPublicaDTO;
import com.tp.donatrack.dtos.TopDonanteMesDTO;
import com.tp.donatrack.repositories.DonacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Consultas públicas (sin autenticación) sobre donaciones entregadas:
 * las destacadas del último mes para la landing y las entregas para el mapa.
 */
@Service
public class DonacionPublicaService {

    private static final String ENTREGADA = "ENTREGADA";
    private static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");

    private final DonacionRepository donacionRepository;
    private final EntidadBeneficiariaService entidadBeneficiariaService;
    private final Clock clock;

    @Autowired
    public DonacionPublicaService(DonacionRepository donacionRepository,
                                  EntidadBeneficiariaService entidadBeneficiariaService) {
        this(donacionRepository, entidadBeneficiariaService, Clock.system(ZONA_ARGENTINA));
    }

    DonacionPublicaService(DonacionRepository donacionRepository,
                           EntidadBeneficiariaService entidadBeneficiariaService,
                           Clock clock) {
        this.donacionRepository = donacionRepository;
        this.entidadBeneficiariaService = entidadBeneficiariaService;
        this.clock = clock;
    }

    /**
     * Devuelve el primer puesto (o los donantes empatados en el primer puesto)
     * con mayor cantidad de donaciones registradas en el mes calendario vigente.
     */
    @Transactional(readOnly = true)
    public List<TopDonanteMesDTO> topDonanteDelMes() {
        YearMonth mesActual = YearMonth.now(clock.withZone(ZONA_ARGENTINA));
        Date inicio = Date.from(mesActual.atDay(1).atStartOfDay(ZONA_ARGENTINA).toInstant());
        Date fin = Date.from(mesActual.plusMonths(1).atDay(1).atStartOfDay(ZONA_ARGENTINA).toInstant());

        List<Object[]> resultados = donacionRepository.contarDonacionesPorDonanteEnPeriodo(inicio, fin);
        if (resultados == null || resultados.isEmpty()) {
            return List.of();
        }

        long maxDonaciones = ((Number) resultados.get(0)[1]).longValue();
        if (maxDonaciones <= 0) {
            return List.of();
        }

        return resultados.stream()
                .filter(fila -> ((Number) fila[1]).longValue() == maxDonaciones)
                .map(fila -> {
                    Donante donante = (Donante) fila[0];
                    String nombre = donante != null ? donante.getNombreCompleto() : "Donante Anónimo";
                    return new TopDonanteMesDTO(nombre, maxDonaciones, mesActual.getYear(), mesActual.getMonthValue());
                })
                .toList();
    }

    /** Entregas de los últimos 30 días, de la más reciente a la más vieja. */
    @Transactional(readOnly = true)
    public List<DonacionPublicaDTO> destacadasUltimoMes(int limite) {
        LocalDateTime desde = LocalDateTime.now().minusDays(30);
        return entregadas().stream()
                .filter(d -> d.fechaEntrega() != null && d.fechaEntrega().isAfter(desde))
                .limit(Math.max(1, Math.min(limite, 50)))
                .toList();
    }

    /** Entregas que tienen coordenadas, para dibujarlas en el mapa. */
    @Transactional(readOnly = true)
    public List<DonacionPublicaDTO> entregasParaMapa() {
        return entregadas().stream()
                .filter(d -> d.latitud() != null && d.longitud() != null)
                .toList();
    }

    private List<DonacionPublicaDTO> entregadas() {
        List<DonacionSegmentada> segmentadas = donacionRepository.findSegmentadasRecientesByEstado(
                        com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada.ENTREGADA,
                        org.springframework.data.domain.PageRequest.of(0, 500)).stream()
                .filter(s -> s.getEstado() != null && ENTREGADA.equals(s.getEstado().getNombre()))
                .toList();

        Map<Long, EntidadBeneficiaria> entidades = entidadesPorId(segmentadas.stream()
                .map(DonacionSegmentada::getEntidadBeneficiariaAsignadaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));

        return segmentadas.stream()
                .map(s -> aDTO(s, entidades.get(s.getEntidadBeneficiariaAsignadaId())))
                .sorted(Comparator.comparing(DonacionPublicaDTO::fechaEntrega,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /**
     * La segmentada guarda el id de la persona jurídica de la entidad
     * (EnDeposito.asignar), así que se busca y se indexa por ese id.
     */
    private Map<Long, EntidadBeneficiaria> entidadesPorId(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return entidadBeneficiariaService.listarPorPersonaJuridicaIds(ids).stream()
                .filter(e -> e.getDatosDeEntidad() != null)
                .collect(Collectors.toMap(e -> e.getDatosDeEntidad().getId(), Function.identity(),
                        (a, b) -> a));
    }

    private DonacionPublicaDTO aDTO(DonacionSegmentada s, EntidadBeneficiaria entidad) {
        PersonaJuridica pj = entidad != null ? entidad.getDatosDeEntidad() : null;
        Direccion dir = pj != null ? pj.getDireccion() : null;

        String nombreEntidad = s.getEntidadBeneficiariaNombre() != null
                ? s.getEntidadBeneficiariaNombre()
                : (pj != null ? pj.getRazonSocial() : null);

        var sub = s.getSubCategoria();
        String categoria = s.getCategoriaBien() != null ? s.getCategoriaBien().name()
                : (sub != null && sub.getCategoria() != null ? sub.getCategoria().name() : null);

        List<String> fotosUrls = s.getFotosEntrega() == null ? List.of()
                : s.getFotosEntrega().stream()
                .map(FotoEntrega::getFotoUrl)
                .filter(Objects::nonNull)
                .toList();

        return new DonacionPublicaDTO(
                s.getId(),
                categoria,
                sub != null ? sub.getDescripcion() : null,
                s.getCantidad(),
                sub != null && sub.getUnidad() != null ? sub.getUnidad().name() : null,
                nombreEntidad,
                dir != null ? dir.getDireccion() : null,
                dir != null ? dir.getLatitud() : null,
                dir != null ? dir.getLongitud() : null,
                fechaEntrega(s),
                fotosUrls);
    }

    /** Fecha del evento que pasó la donación a ENTREGADA; si no hay, la del comprobante. */
    private LocalDateTime fechaEntrega(DonacionSegmentada s) {
        LocalDateTime porHistorial = s.getHistorial().stream()
                .filter(e -> e.getEstadoNuevo() != null && ENTREGADA.equals(e.getEstadoNuevo().getNombre()))
                .map(EventoTrazabilidad::getFecha)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        if (porHistorial != null) return porHistorial;
        var comprobante = s.getComprobanteRecepcionDonacion();
        return comprobante != null ? comprobante.getFechaEntrega() : null;
    }
}
