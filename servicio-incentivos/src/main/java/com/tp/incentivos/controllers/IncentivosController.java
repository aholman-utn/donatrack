package com.tp.incentivos.controllers;

import com.tp.commons.dtos.incentivos.EvaluacionMisionResponseDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tp.commons.domain.donantes.Nivel;
import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.misiones.MisionDonacionesExitosas;
import com.tp.incentivos.repositories.DonanteProyeccionRepository;
import com.tp.incentivos.repositories.MetricasDonanteProyeccionRepository;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.MisionRepository;
import com.tp.incentivos.dtos.EntregaDonacionDTO;
import com.tp.incentivos.dtos.RankingItemDTO;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.dtos.RankingMensualPublicoDTO;
import com.tp.incentivos.services.IncentivosService;
import com.tp.incentivos.services.RankingMensualService;
import com.tp.incentivos.services.ServicioRanking;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.HttpStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/incentivos")
public class IncentivosController {

    private final IncentivosService service;
    private final ServicioRanking servicioRanking;
    private final RankingMensualService rankingMensualService;
    private final MisionRepository misiones;
    private final MisionCompletadaRepository misionesCompletadas;
    private final DonanteProyeccionRepository donanteProyecciones;
    private final MetricasDonanteProyeccionRepository metricasProyecciones;
    private final ObjectMapper objectMapper;

    public IncentivosController(
            IncentivosService service,
            ServicioRanking servicioRanking,
            RankingMensualService rankingMensualService,
            MisionRepository misiones,
            MisionCompletadaRepository misionesCompletadas,
            DonanteProyeccionRepository donanteProyecciones,
            MetricasDonanteProyeccionRepository metricasProyecciones,
            ObjectMapper objectMapper) {
        this.service = service;
        this.servicioRanking = servicioRanking;
        this.rankingMensualService = rankingMensualService;
        this.misiones = misiones;
        this.misionesCompletadas = misionesCompletadas;
        this.donanteProyecciones = donanteProyecciones;
        this.metricasProyecciones = metricasProyecciones;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/misiones")
    public List<MisionCatalogo> catalogo() {
        return Nivel.values().stream()
                .flatMap(nivel -> misiones.findByNivelOrderByOrdenAsc(nivel).stream())
                .map(mision -> new MisionCatalogo(mision.getOrden(), mision.getNivel().getNombre(),
                        mision.getTitulo(), mision.getDescripcion(), mision.getObjetivo(),
                        mision instanceof MisionDonacionesExitosas))
                .toList();
    }

    public record MisionCatalogo(int orden, String nivel, String titulo, String descripcion,
                                 int objetivo, boolean progresoEnUnidades) {}

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleNotFound(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    /**
     * Recibe notificación del servicio-donaciones cuando una donación es entregada.
     * Procesa el impacto en métricas y misiones del donante.
     * POST /incentivos/entrega
     */
    @PostMapping("/entrega")
    public ResponseEntity<EvaluacionMisionResponseDTO> procesarEntrega(@Valid @RequestBody EntregaDonacionDTO dto) {
        EvaluacionMisionResponseDTO resultado = service.procesarNuevaEntrega(dto);
        return ResponseEntity.ok(resultado);
    }

    /**
     * Retorna el ranking global de donantes.
     * GET /incentivos/ranking
     */
    @GetMapping("/ranking")
    public ResponseEntity<List<RankingItemDTO>> obtenerRanking() {
        return ResponseEntity.ok(servicioRanking.obtenerRankingCompleto());
    }

    @GetMapping("/ranking/mensual")
    public ResponseEntity<List<RankingMensualItemDTO>> obtenerRankingMensual(
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Integer mes) {
        return ResponseEntity.ok(rankingMensualService.obtenerRanking(anio, mes));
    }

    @GetMapping("/ranking/mensual/periodos")
    public ResponseEntity<List<Map<String, Integer>>> obtenerPeriodosRankingMensual() {
        return ResponseEntity.ok(rankingMensualService.obtenerPeriodosDisponibles());
    }

    @GetMapping("/publico/ranking-mensual-top3")
    public ResponseEntity<List<RankingMensualPublicoDTO>> obtenerRankingMensualTop3Publico() {
        List<RankingMensualPublicoDTO> top3 = rankingMensualService.obtenerRanking(null, null).stream()
                .filter(r -> r.getPosicion() <= 3)
                .map(r -> new RankingMensualPublicoDTO(
                        r.getAnio(),
                        r.getMes(),
                        r.getPosicion(),
                        r.getNombreDonante(),
                        r.getMisionesCompletadas()))
                .toList();
        return ResponseEntity.ok(top3);
    }

    @GetMapping("/donantes/{donanteId}/metricas")
    public ResponseEntity<Map<String, Object>> obtenerMetricasDonante(@PathVariable Long donanteId) {
        Map<String, Object> metricas = new LinkedHashMap<>();
        metricasProyecciones.findById(donanteId).ifPresent(m -> {
            try {
                metricas.putAll(objectMapper.readValue(m.getPayloadJson(), new TypeReference<>() {}));
            } catch (Exception ignored) { }
        });
        donanteProyecciones.findById(donanteId).ifPresent(d ->
                metricas.put("categoriaDonante", d.getNivel() != null ? d.getNivel().getNombre() : "COLABORADOR"));
        metricas.put("misionesCompletadasCount", misionesCompletadas.findByDonanteIdOrderByFechaCompletadoDesc(donanteId).size());
        return ResponseEntity.ok(metricas);
    }

    @GetMapping("/donantes/{donanteId}/insignias")
    public ResponseEntity<List<MisionCompletada>> obtenerInsigniasDonante(@PathVariable Long donanteId) {
        return ResponseEntity.ok(misionesCompletadas.findByDonanteIdOrderByFechaCompletadoDesc(donanteId));
    }
}
