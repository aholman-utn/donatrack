package com.tp.incentivos.services;

import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.ranking.RankingMensual;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.RankingMensualRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RankingMensualService {

    private static final Logger logger = LoggerFactory.getLogger(RankingMensualService.class);

    private final MisionCompletadaRepository misionCompletadaRepository;
    private final RankingMensualRepository rankingMensualRepository;

    public RankingMensualService(
            MisionCompletadaRepository misionCompletadaRepository,
            RankingMensualRepository rankingMensualRepository) {
        this.misionCompletadaRepository = misionCompletadaRepository;
        this.rankingMensualRepository = rankingMensualRepository;
    }

    @Scheduled(cron = "0 0 0 1 * *")
    @Transactional
    public void generarRankingMesAnterior() {
        YearMonth mesAnterior = YearMonth.now().minusMonths(1);
        logger.info("Ejecutando cálculo programado de ranking mensual para {}/{}", mesAnterior.getYear(), mesAnterior.getMonthValue());
        calcularYGuardarRanking(mesAnterior);
    }

    @Transactional
    public List<RankingMensualItemDTO> calcularYGuardarRanking(YearMonth periodo) {
        int anio = periodo.getYear();
        int mes = periodo.getMonthValue();

        if (rankingMensualRepository.existsByAnioAndMes(anio, mes)) {
            logger.info("El ranking mensual para {}/{} ya fue calculado previamente.", anio, mes);
            return rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(anio, mes)
                    .stream()
                    .map(this::toDTO)
                    .toList();
        }

        LocalDateTime inicio = periodo.atDay(1).atStartOfDay();
        LocalDateTime fin = periodo.atEndOfMonth().atTime(LocalTime.MAX);

        List<MisionCompletada> completadas = misionCompletadaRepository.findByFechaCompletadoBetween(inicio, fin);

        Map<Long, List<MisionCompletada>> porDonante = completadas.stream()
                .collect(Collectors.groupingBy(MisionCompletada::getDonanteId));

        List<Map.Entry<Long, List<MisionCompletada>>> ordenados = porDonante.entrySet().stream()
                .sorted(Comparator
                        .<Map.Entry<Long, List<MisionCompletada>>>comparingInt(e -> e.getValue().size())
                        .reversed()
                        .thenComparing(Map.Entry::getKey))
                .toList();

        List<RankingMensual> entidades = new ArrayList<>();
        int pos = 1;
        for (Map.Entry<Long, List<MisionCompletada>> entry : ordenados) {
            String nombre = entry.getValue().stream()
                    .map(MisionCompletada::getNombreDonante)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);

            entidades.add(RankingMensual.builder()
                    .anio(anio)
                    .mes(mes)
                    .donanteId(entry.getKey())
                    .nombreDonante(nombre)
                    .misionesCompletadas(entry.getValue().size())
                    .posicion(pos++)
                    .build());
        }

        List<RankingMensual> guardados = rankingMensualRepository.saveAll(entidades);
        return guardados.stream().map(this::toDTO).toList();
    }

    public List<RankingMensualItemDTO> obtenerRanking(Integer anio, Integer mes) {
        if (anio != null && mes != null) {
            return rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(anio, mes)
                    .stream()
                    .map(this::toDTO)
                    .toList();
        }

        return rankingMensualRepository.findTopByOrderByAnioDescMesDesc()
                .map(ultimo -> rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(ultimo.getAnio(), ultimo.getMes())
                        .stream()
                        .map(this::toDTO)
                        .toList())
                .orElse(List.of());
    }

    public List<Map<String, Integer>> obtenerPeriodosDisponibles() {
        return rankingMensualRepository.findPeriodosDisponibles().stream()
                .map(row -> Map.of(
                        "anio", ((Number) row[0]).intValue(),
                        "mes", ((Number) row[1]).intValue()))
                .toList();
    }

    private RankingMensualItemDTO toDTO(RankingMensual r) {
        return RankingMensualItemDTO.builder()
                .anio(r.getAnio())
                .mes(r.getMes())
                .posicion(r.getPosicion())
                .donanteId(r.getDonanteId())
                .nombreDonante(r.getNombreDonante())
                .misionesCompletadas(r.getMisionesCompletadas())
                .destacado(r.getPosicion() <= 3)
                .build();
    }
}
