package com.tp.incentivos.repositories;

import com.tp.incentivos.domain.proyecciones.MetricasDonanteProyeccion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MetricasDonanteProyeccionRepository extends JpaRepository<MetricasDonanteProyeccion, Long> {
}
