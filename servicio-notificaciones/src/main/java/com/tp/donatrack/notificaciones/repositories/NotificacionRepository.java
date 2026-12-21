package com.tp.donatrack.notificaciones.repositories;

import com.tp.donatrack.notificaciones.domain.entities.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findByIdPersona(Long idPersona);

    List<Notificacion> findByIdPersonaOrderByFechaDesc(Long idPersona);

    List<Notificacion> findTop100ByIdPersonaOrderByFechaDesc(Long idPersona);

    List<Notificacion> findTop200ByOrderByFechaDesc();
}