package com.tp.incentivos.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.dtos.RankingMensualPublicoDTO;
import com.tp.incentivos.repositories.DonanteProyeccionRepository;
import com.tp.incentivos.repositories.MetricasDonanteProyeccionRepository;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.MisionRepository;
import com.tp.incentivos.services.IncentivosService;
import com.tp.incentivos.services.RankingMensualService;
import com.tp.incentivos.services.ServicioRanking;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncentivosControllerRankingTest {

    @Mock
    private IncentivosService service;
    @Mock
    private ServicioRanking servicioRanking;
    @Mock
    private RankingMensualService rankingMensualService;
    @Mock
    private MisionRepository misiones;
    @Mock
    private MisionCompletadaRepository misionesCompletadas;
    @Mock
    private DonanteProyeccionRepository donanteProyecciones;
    @Mock
    private MetricasDonanteProyeccionRepository metricasProyecciones;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private IncentivosController controller;

    private RankingMensualItemDTO item(int anio, int mes, int pos, Long donanteId, String nombre, int misiones) {
        return RankingMensualItemDTO.builder()
                .anio(anio)
                .mes(mes)
                .posicion(pos)
                .donanteId(donanteId)
                .nombreDonante(nombre)
                .misionesCompletadas(misiones)
                .destacado(pos <= 3)
                .build();
    }

    @Test
    @DisplayName("Endpoint público Top 3 devuelve solo los tres primeros puestos del mes actual sin donanteId")
    void top3PublicoDevuelveSoloTresPrimerosSinId() {
        when(rankingMensualService.obtenerRankingMesActual()).thenReturn(List.of(
                item(2026, 12, 1, 101L, "Ana", 5),
                item(2026, 12, 2, 102L, "Luis", 4),
                item(2026, 12, 3, 103L, "Marta", 3),
                item(2026, 12, 4, 104L, "Pedro", 1)
        ));

        ResponseEntity<List<RankingMensualPublicoDTO>> resp = controller.obtenerRankingMensualTop3Publico();

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        List<RankingMensualPublicoDTO> body = resp.getBody();
        assertNotNull(body);
        assertEquals(3, body.size());
        assertEquals(new RankingMensualPublicoDTO(2026, 12, 1, "Ana", 5), body.get(0));
        assertEquals(new RankingMensualPublicoDTO(2026, 12, 2, "Luis", 4), body.get(1));
        assertEquals(new RankingMensualPublicoDTO(2026, 12, 3, "Marta", 3), body.get(2));
        verify(rankingMensualService).obtenerRankingMesActual();
    }

    @Test
    @DisplayName("Consulta administrativa mensual delega mes en curso y mes cerrado completos")
    void rankingMensualAdminDelegaCompleto() {
        List<RankingMensualItemDTO> enCurso = List.of(
                item(2026, 12, 1, 101L, "Ana", 5),
                item(2026, 12, 4, 104L, "Pedro", 1)
        );
        List<RankingMensualItemDTO> cerrado = List.of(
                item(2026, 11, 1, 102L, "Luis", 3)
        );
        when(rankingMensualService.obtenerRanking(2026, 12)).thenReturn(enCurso);
        when(rankingMensualService.obtenerRanking(2026, 11)).thenReturn(cerrado);

        ResponseEntity<List<RankingMensualItemDTO>> r1 = controller.obtenerRankingMensual(2026, 12);
        ResponseEntity<List<RankingMensualItemDTO>> r2 = controller.obtenerRankingMensual(2026, 11);

        assertEquals(HttpStatus.OK, r1.getStatusCode());
        assertEquals(2, r1.getBody().size());
        assertEquals(HttpStatus.OK, r2.getStatusCode());
        assertEquals(1, r2.getBody().size());
        verify(rankingMensualService).obtenerRanking(2026, 12);
        verify(rankingMensualService).obtenerRanking(2026, 11);
    }

    @Test
    @DisplayName("Endpoint de períodos devuelve EN_CURSO y CONSOLIDADO desde el servicio")
    void periodosRankingMensualDevuelveEnCursoYConsolidados() {
        List<Map<String, Object>> periodos = List.of(
                Map.of("anio", 2026, "mes", 12, "estado", "EN_CURSO"),
                Map.of("anio", 2026, "mes", 11, "estado", "CONSOLIDADO")
        );
        when(rankingMensualService.obtenerPeriodosDisponibles()).thenReturn(periodos);

        ResponseEntity<List<Map<String, Object>>> resp = controller.obtenerPeriodosRankingMensual();

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(periodos, resp.getBody());
        verify(rankingMensualService).obtenerPeriodosDisponibles();
    }
}
