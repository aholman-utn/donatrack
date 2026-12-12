package com.tp.incentivos.services;

import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.ranking.RankingMensual;
import com.tp.incentivos.dtos.RankingMensualItemDTO;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import com.tp.incentivos.repositories.RankingMensualRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RankingMensualService {

    public static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    public static final String ESTADO_EN_CURSO = "EN_CURSO";
    public static final String ESTADO_CONSOLIDADO = "CONSOLIDADO";

    private static final Logger logger = LoggerFactory.getLogger(RankingMensualService.class);

    private final MisionCompletadaRepository misionCompletadaRepository;
    private final RankingMensualRepository rankingMensualRepository;
    private final Clock clock;

    @Autowired
    public RankingMensualService(
            MisionCompletadaRepository misionCompletadaRepository,
            RankingMensualRepository rankingMensualRepository) {
        this(misionCompletadaRepository, rankingMensualRepository, Clock.system(ZONA_ARGENTINA));
    }

    RankingMensualService(
            MisionCompletadaRepository misionCompletadaRepository,
            RankingMensualRepository rankingMensualRepository,
            Clock clock) {
        this.misionCompletadaRepository = misionCompletadaRepository;
        this.rankingMensualRepository = rankingMensualRepository;
        this.clock = clock;
    }

    private YearMonth mesActual() {
        return YearMonth.now(clock.withZone(ZONA_ARGENTINA));
    }

    @Scheduled(cron = "0 0 0 1 * *", zone = "America/Argentina/Buenos_Aires")
    @Transactional
    public void generarRankingMesAnterior() {
        YearMonth mesAnterior = mesActual().minusMonths(1);
        logger.info("Ejecutando cálculo programado de ranking mensual para {}/{}", mesAnterior.getYear(), mesAnterior.getMonthValue());
        calcularYGuardarRanking(mesAnterior);
    }

    /**
     * Recupera el cierre del mes anterior si la aplicación estaba apagada cuando
     * correspondía ejecutarlo. Es idempotente y nunca persiste el mes en curso.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recuperarCierreOmitido() {
        try {
            generarRankingMesAnterior();
        } catch (Exception e) {
            logger.warn("No se pudo recuperar el cierre del ranking mensual anterior: {}", e.getMessage());
        }
    }

    /**
     * Único criterio de cálculo del ranking de un período: cuenta misiones completadas
     * (todas las categorías) en [inicio, fin) agrupadas por donante. No persiste nada.
     */
    public List<RankingMensual> calcularRanking(YearMonth periodo) {
        LocalDateTime inicio = periodo.atDay(1).atStartOfDay();
        LocalDateTime finExclusivo = periodo.plusMonths(1).atDay(1).atStartOfDay();

        List<MisionCompletada> completadas = misionCompletadaRepository
                .findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(inicio, finExclusivo);

        Map<Long, List<MisionCompletada>> porDonante = completadas.stream()
                .collect(Collectors.groupingBy(MisionCompletada::getDonanteId));

        List<Map.Entry<Long, List<MisionCompletada>>> ordenados = porDonante.entrySet().stream()
                .sorted(Comparator
                        .<Map.Entry<Long, List<MisionCompletada>>>comparingInt(e -> e.getValue().size())
                        .reversed()
                        .thenComparing(Map.Entry::getKey))
                .toList();

        List<RankingMensual> ranking = new ArrayList<>();
        int pos = 1;
        for (Map.Entry<Long, List<MisionCompletada>> entry : ordenados) {
            String nombre = entry.getValue().stream()
                    .map(MisionCompletada::getNombreDonante)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);

            ranking.add(RankingMensual.builder()
                    .anio(periodo.getYear())
                    .mes(periodo.getMonthValue())
                    .donanteId(entry.getKey())
                    .nombreDonante(nombre)
                    .misionesCompletadas(entry.getValue().size())
                    .posicion(pos++)
                    .build());
        }
        return ranking;
    }

    @Transactional
    public List<RankingMensualItemDTO> calcularYGuardarRanking(YearMonth periodo) {
        int anio = periodo.getYear();
        int mes = periodo.getMonthValue();

        if (periodo.equals(mesActual()) || periodo.isAfter(mesActual())) {
            throw new IllegalArgumentException("No se puede consolidar un período que no está cerrado: " + periodo);
        }

        if (rankingMensualRepository.existsByAnioAndMes(anio, mes)) {
            logger.info("El ranking mensual para {}/{} ya fue calculado previamente.", anio, mes);
            return rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(anio, mes)
                    .stream()
                    .map(this::toDTO)
                    .toList();
        }

        List<RankingMensual> guardados = rankingMensualRepository.saveAll(calcularRanking(periodo));
        return guardados.stream().map(this::toDTO).toList();
    }

    /** Ranking dinámico del mes calendario en curso (no se persiste). */
    public List<RankingMensualItemDTO> obtenerRankingMesActual() {
        return calcularRanking(mesActual()).stream().map(this::toDTO).toList();
    }

    /**
     * Mes en curso: cálculo dinámico. Mes cerrado: datos consolidados en ranking_mensual.
     * Sin parámetros se devuelve el mes en curso. Los períodos futuros se rechazan.
     */
    public List<RankingMensualItemDTO> obtenerRanking(Integer anio, Integer mes) {
        if (anio == null || mes == null) {
            return obtenerRankingMesActual();
        }

        YearMonth solicitado;
        try {
            solicitado = YearMonth.of(anio, mes);
        } catch (java.time.DateTimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Período inválido");
        }

        YearMonth actual = mesActual();
        if (solicitado.isAfter(actual)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede consultar un período futuro");
        }
        if (solicitado.equals(actual)) {
            return obtenerRankingMesActual();
        }

        return rankingMensualRepository.findByAnioAndMesOrderByPosicionAsc(anio, mes)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    /** Mes en curso (siempre) más los períodos efectivamente consolidados, del más reciente al más antiguo. */
    public List<Map<String, Object>> obtenerPeriodosDisponibles() {
        YearMonth actual = mesActual();
        List<Map<String, Object>> periodos = new ArrayList<>();
        periodos.add(Map.of("anio", actual.getYear(), "mes", actual.getMonthValue(), "estado", ESTADO_EN_CURSO));

        rankingMensualRepository.findPeriodosDisponibles().stream()
                .map(row -> YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue()))
                .filter(p -> p.isBefore(actual))
                .forEach(p -> periodos.add(Map.of("anio", p.getYear(), "mes", p.getMonthValue(), "estado", ESTADO_CONSOLIDADO)));
        return periodos;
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
