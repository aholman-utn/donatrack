package com.tp.incentivos.services;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.ranking.RankingMensual;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.RankingMensualRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RankingMensualServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");

    @Mock
    private MisionCompletadaRepository misionCompletadaRepository;
    @Mock
    private RankingMensualRepository rankingMensualRepository;

    private RankingMensualService rankingMensualService;

    @BeforeEach
    void setUp() {
        // 12/12/2026 16:00 en Argentina => mes en curso: diciembre 2026
        Clock clock = Clock.fixed(Instant.parse("2026-12-12T19:00:00Z"), ZONA);
        rankingMensualService = new RankingMensualService(misionCompletadaRepository, rankingMensualRepository, clock);
    }

    private MisionCompletada mision(long donante, String nombre, Nivel nivel, LocalDateTime fecha) {
        return MisionCompletada.builder().donanteId(donante).nombreDonante(nombre).categoria(nivel).fechaCompletado(fecha).build();
    }

    @Test
    @DisplayName("Consolida un mes cerrado contando todas las categorías y destacando el top 3")
    void calculaRankingYDestacaTop3() {
        YearMonth periodo = YearMonth.of(2026, 4);
        when(rankingMensualRepository.existsByAnioAndMes(2026, 4)).thenReturn(false);
        when(misionCompletadaRepository.findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(any(), any())).thenReturn(List.of(
                mision(10L, "Ana", Nivel.COLABORADOR, LocalDateTime.of(2026, 4, 5, 10, 0)),
                mision(10L, "Ana", Nivel.SOSTENEDOR, LocalDateTime.of(2026, 4, 15, 10, 0)),
                mision(20L, "Luis", Nivel.TRANSFORMADOR, LocalDateTime.of(2026, 4, 20, 10, 0))
        ));
        when(rankingMensualRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<RankingMensualItemDTO> resultado = rankingMensualService.calcularYGuardarRanking(periodo);

        assertEquals(2, resultado.size());
        assertEquals(10L, resultado.get(0).getDonanteId());
        assertEquals(2, resultado.get(0).getMisionesCompletadas());
        assertEquals(1, resultado.get(0).getPosicion());
        assertTrue(resultado.get(0).isDestacado());
        assertEquals(20L, resultado.get(1).getDonanteId());
        assertEquals(2, resultado.get(1).getPosicion());
    }

    @Test
    @DisplayName("No duplica registros si el período ya fue calculado")
    void noDuplicaSiYaExiste() {
        YearMonth periodo = YearMonth.of(2026, 4);
        when(rankingMensualRepository.existsByAnioAndMes(2026, 4)).thenReturn(true);
        when(rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(2026, 4)).thenReturn(List.of(
                RankingMensual.builder().anio(2026).mes(4).donanteId(10L).misionesCompletadas(2).posicion(1).build()
        ));

        List<RankingMensualItemDTO> resultado = rankingMensualService.calcularYGuardarRanking(periodo);

        verify(rankingMensualRepository, never()).saveAll(any());
        assertEquals(1, resultado.size());
    }

    @Test
    @DisplayName("No permite consolidar el mes en curso")
    void noConsolidaMesEnCurso() {
        assertThrows(IllegalArgumentException.class,
                () -> rankingMensualService.calcularYGuardarRanking(YearMonth.of(2026, 12)));
        verify(rankingMensualRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Ranking dinámico: intervalo semiabierto del mes actual, orden y desempate, sin persistir")
    void rankingDinamicoMesActual() {
        when(misionCompletadaRepository.findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(any(), any())).thenReturn(List.of(
                mision(30L, "Zoe", Nivel.COLABORADOR, LocalDateTime.of(2026, 12, 2, 9, 0)),
                mision(20L, "Luis", Nivel.SOSTENEDOR, LocalDateTime.of(2026, 12, 3, 9, 0)),
                mision(10L, "Ana", Nivel.TRANSFORMADOR, LocalDateTime.of(2026, 12, 4, 9, 0)),
                mision(10L, "Ana", Nivel.COLABORADOR, LocalDateTime.of(2026, 12, 5, 9, 0)),
                mision(40L, "Eva", Nivel.COLABORADOR, LocalDateTime.of(2026, 12, 6, 9, 0))
        ));

        List<RankingMensualItemDTO> r = rankingMensualService.obtenerRankingMesActual();

        ArgumentCaptor<LocalDateTime> inicio = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> fin = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(misionCompletadaRepository).findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(inicio.capture(), fin.capture());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), inicio.getValue());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), fin.getValue());

        assertEquals(List.of(10L, 20L, 30L, 40L), r.stream().map(RankingMensualItemDTO::getDonanteId).toList());
        assertEquals(2, r.get(0).getMisionesCompletadas());
        assertEquals(List.of(true, true, true, false), r.stream().map(RankingMensualItemDTO::isDestacado).toList());
        verifyNoInteractions(rankingMensualRepository);
    }

    @Test
    @DisplayName("Consulta del mes actual es dinámica; de un mes cerrado usa lo persistido sin recalcular")
    void obtenerRankingSegunPeriodo() {
        when(misionCompletadaRepository.findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(any(), any())).thenReturn(List.of());
        assertTrue(rankingMensualService.obtenerRanking(2026, 12).isEmpty());
        assertTrue(rankingMensualService.obtenerRanking(null, null).isEmpty());

        when(rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(2026, 11)).thenReturn(List.of(
                RankingMensual.builder().anio(2026).mes(11).donanteId(10L).misionesCompletadas(3).posicion(1).build()));
        assertEquals(1, rankingMensualService.obtenerRanking(2026, 11).size());
        verify(misionCompletadaRepository, times(2)).findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(any(), any());
    }

    @Test
    @DisplayName("Rechaza períodos futuros")
    void rechazaPeriodoFuturo() {
        assertThrows(ResponseStatusException.class, () -> rankingMensualService.obtenerRanking(2027, 1));
    }

    @Test
    @DisplayName("Períodos: incluye el mes en curso aunque no esté consolidado y los consolidados anteriores")
    void periodosIncluyenMesEnCurso() {
        when(rankingMensualRepository.findPeriodosDisponibles()).thenReturn(List.of(
                new Object[]{2026, 11}, new Object[]{2026, 10}));

        List<Map<String, Object>> p = rankingMensualService.obtenerPeriodosDisponibles();

        assertEquals(3, p.size());
        assertEquals(Map.of("anio", 2026, "mes", 12, "estado", "EN_CURSO"), p.get(0));
        assertEquals("CONSOLIDADO", p.get(1).get("estado"));
        assertEquals(11, p.get(1).get("mes"));
        assertEquals(10, p.get(2).get("mes"));
    }
}
