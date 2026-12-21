package com.tp.incentivos.repositories;

import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DonanteProyeccionRepository extends JpaRepository<DonanteProyeccion, Long> {
    java.util.List<DonanteProyeccion> findByFechaUltimaDonacionIsNotNull();
}
