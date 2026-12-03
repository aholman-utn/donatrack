package com.tp.incentivos.services;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.ranking.RankingMensual;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.RankingMensualRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RankingMensualServiceTest {

    @Mock
    private MisionCompletadaRepository misionCompletadaRepository;
    @Mock
    private RankingMensualRepository rankingMensualRepository;

    @InjectMocks
    private RankingMensualService rankingMensualService;

    @Test
    @DisplayName("Calcula ranking mensual contando misiones de todas las categorías y destacando top 3")
    void calculaRankingYDestacaTop3() {
        YearMonth periodo = YearMonth.of(2026, 4);
        when(rankingMensualRepository.existsByAnioAndMes(2026, 4)).thenReturn(false);
        when(misionCompletadaRepository.findByFechaCompletadoBetween(any(), any())).thenReturn(List.of(
                MisionCompletada.builder().donanteId(10L).nombreDonante("Ana").categoria(Nivel.COLABORADOR).fechaCompletado(LocalDateTime.of(2026, 4, 5, 10, 0)).build(),
                MisionCompletada.builder().donanteId(10L).nombreDonante("Ana").categoria(Nivel.SOSTENEDOR).fechaCompletado(LocalDateTime.of(2026, 4, 15, 10, 0)).build(),
                MisionCompletada.builder().donanteId(20L).nombreDonante("Luis").categoria(Nivel.TRANSFORMADOR).fechaCompletado(LocalDateTime.of(2026, 4, 20, 10, 0)).build()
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
        assertTrue(resultado.get(1).isDestacado());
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
}
