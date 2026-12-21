package com.tp.incentivos.repositories;

import com.tp.incentivos.domain.misiones.MisionCompletada;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MisionCompletadaRepository extends JpaRepository<MisionCompletada, Long> {

    List<MisionCompletada> findByFechaCompletadoBetween(LocalDateTime inicio, LocalDateTime fin);

    /** Intervalo semiabierto: fechaCompletado >= inicio AND fechaCompletado < finExclusivo. */
    List<MisionCompletada> findByFechaCompletadoGreaterThanEqualAndFechaCompletadoLessThan(
            LocalDateTime inicio, LocalDateTime finExclusivo);

    List<MisionCompletada> findByDonanteIdOrderByFechaCompletadoDesc(Long donanteId);

    @org.springframework.data.jpa.repository.Query("SELECT m.donanteId, COUNT(m) FROM MisionCompletada m GROUP BY m.donanteId")
    List<Object[]> contarPorDonante();
}
