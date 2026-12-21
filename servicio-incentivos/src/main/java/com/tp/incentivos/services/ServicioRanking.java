package com.tp.incentivos.services;

import com.tp.incentivos.domain.misiones.MisionCompletada;
import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import com.tp.incentivos.dtos.RankingItemDTO;
import com.tp.incentivos.repositories.DonanteProyeccionRepository;
import com.tp.incentivos.repositories.MisionCompletadaRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class ServicioRanking {

    private final DonanteProyeccionRepository donanteProyeccionRepository;
    private final MisionCompletadaRepository misionCompletadaRepository;

    public ServicioRanking(
            DonanteProyeccionRepository donanteProyeccionRepository,
            MisionCompletadaRepository misionCompletadaRepository) {
        this.donanteProyeccionRepository = donanteProyeccionRepository;
        this.misionCompletadaRepository = misionCompletadaRepository;
    }

    public List<RankingItemDTO> obtenerRankingCompleto() {
        Map<Long, Long> misionesPorDonante = misionCompletadaRepository.contarPorDonante().stream()
                .collect(Collectors.toMap(f -> ((Number) f[0]).longValue(), f -> ((Number) f[1]).longValue()));

        List<DonanteProyeccion> donantes = donanteProyeccionRepository.findAll();

        List<RankingItemDTO> ordenados = donantes.stream()
                .map(d -> RankingItemDTO.builder()
                        .donanteId(d.getDonanteId().intValue())
                        .categoriaDonante(d.getNivel() != null ? d.getNivel().getNombre() : "COLABORADOR")
                        .totalMisionesCompletadas(misionesPorDonante.getOrDefault(d.getDonanteId(), 0L).intValue())
                        .totalDonacionesExitosas(0)
                        .build())
                .sorted(Comparator.comparingInt(RankingItemDTO::getTotalMisionesCompletadas).reversed()
                        .thenComparingInt(RankingItemDTO::getDonanteId))
                .toList();

        AtomicInteger pos = new AtomicInteger(1);
        ordenados.forEach(item -> item.setPosicion(pos.getAndIncrement()));
        return ordenados;
    }
}
