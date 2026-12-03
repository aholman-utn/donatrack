package com.tp.incentivos.repositories;

import com.tp.incentivos.domain.ranking.RankingMensual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RankingMensualRepository extends JpaRepository<RankingMensual, Long> {

    List<RankingMensual> findByAnioAndMesOrderByPosicionAsc(int anio, int mes);

    boolean existsByAnioAndMes(int anio, int mes);

    @Query("SELECT DISTINCT r.anio, r.mes FROM RankingMensual r ORDER BY r.anio DESC, r.mes DESC")
    List<Object[]> findPeriodosDisponibles();

    Optional<RankingMensual> findTopByOrderByAnioDescMesDesc();
}
