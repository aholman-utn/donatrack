package com.tp.incentivos.repositories;

import com.tp.incentivos.domain.proyecciones.EventoDonacionProcesado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EventoDonacionProcesadoRepository extends JpaRepository<EventoDonacionProcesado, Long> {
    Optional<EventoDonacionProcesado> findByEventId(String eventId);
}
