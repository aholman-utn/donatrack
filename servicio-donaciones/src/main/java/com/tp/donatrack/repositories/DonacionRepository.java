package com.tp.donatrack.repositories;

import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacion;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.dtos.ResumenSegmentoDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

/**
 * Repositorio de {@link Donacion}, con búsquedas auxiliares sobre sus
 * segmentadas.
 */
@Repository
public interface DonacionRepository extends JpaRepository<Donacion, Long> {

    /**
     * Cuenta las donaciones registradas por cada donante en el intervalo semiabierto
     * {@code [inicio, fin)}, ordenadas de mayor a menor cantidad.
     */
    @Query("""
            SELECT d.donante, COUNT(d)
            FROM Donacion d
            WHERE d.fechaIngreso >= :inicio AND d.fechaIngreso < :fin
              AND d.donante IS NOT NULL
            GROUP BY d.donante
            ORDER BY COUNT(d) DESC
            """)
    List<Object[]> contarDonacionesPorDonanteEnPeriodo(
            @Param("inicio") Date inicio,
            @Param("fin") Date fin);

    /** Devuelve las donaciones de un donante. */
    @Query("SELECT d FROM Donacion d WHERE d.donante.id = :donanteId")
    List<Donacion> findByDonanteId(@Param("donanteId") Long donanteId);

    @Query("SELECT d FROM Donacion d WHERE d.donante.id = :donanteId")
    Page<Donacion> findByDonanteId(@Param("donanteId") Long donanteId, Pageable pageable);

    /**
     * Devuelve las donaciones que tienen al menos un segmento asignado a la entidad.
     * El id es el de la persona jurídica (lo que guarda entidadBeneficiariaAsignadaId).
     */
    @Query("SELECT DISTINCT d FROM Donacion d JOIN d.donacionesSegmentadas s WHERE s.entidadBeneficiariaAsignadaId = :personaJuridicaId")
    List<Donacion> findConSegmentosAsignadosA(@Param("personaJuridicaId") Long personaJuridicaId);

    /** Devuelve las donaciones según su estado desnormalizado (ej. PENDIENTE / ADJUDICADA). */
    List<Donacion> findByEstado(EstadoDonacion estado);

    /** Busca una donación segmentada por su id, devolviendo {@code null} si no existe. */
    @Query("SELECT s FROM Donacion d JOIN d.donacionesSegmentadas s WHERE s.id = :segmentadaId")
    DonacionSegmentada findSegmentadaById(@Param("segmentadaId") Long segmentadaId);

    /** Devuelve la donación que contiene la segmentada indicada, o {@code null} si no existe. */
    @Query("SELECT d FROM Donacion d JOIN d.donacionesSegmentadas s WHERE s.id = :segmentadaId")
    Donacion findDonacionByDonacionesSegmentadaId(@Param("segmentadaId") Long segmentadaId);

    /** Segmentos en un estado dado, del más viejo al más nuevo, acotados por la página. */
    @Query("SELECT s FROM Donacion d JOIN d.donacionesSegmentadas s WHERE s.estado = :estado ORDER BY s.id")
    List<DonacionSegmentada> findSegmentadasByEstado(@Param("estado") EstadoDonacionSegmentada estado,
                                                     Pageable pagina);

    /** Segmentos en un estado dado, del más nuevo al más viejo, acotados por la página. */
    @Query("SELECT s FROM Donacion d JOIN d.donacionesSegmentadas s WHERE s.estado = :estado ORDER BY s.id DESC")
    List<DonacionSegmentada> findSegmentadasRecientesByEstado(@Param("estado") EstadoDonacionSegmentada estado,
                                                              Pageable pagina);

    /** Devuelve las donaciones segmentadas en depósito de un donante. */
    default List<DonacionSegmentada> findSegmentadasEnDepositoByDonanteId(Long donanteId) {
        return findByDonanteId(donanteId).stream()
                .flatMap(d -> d.getDonacionesSegmentadas().stream())
                .filter(ds -> EstadoDonacionSegmentada.EN_DEPOSITO.equals(ds.getEstado()))
                .toList();
    }

    /** Elimina todas las donaciones. */
    default void clear() {
        deleteAll();
    }

    @Query("""
        SELECT new com.tp.donatrack.dtos.ResumenSegmentoDTO(
            s.id,
            COALESCE(MIN(b.descripcion), sc.descripcion, 'Donación segmentada'),
            COALESCE(sc.descripcion, ''),
            '',
            COALESCE(s.entidadBeneficiariaNombre, ''),
            s.cantidad
        )
        FROM DonacionSegmentada s
        LEFT JOIN s.subCategoria sc
        LEFT JOIN s.bienes b
        WHERE s.id IN :ids
        GROUP BY s.id, sc.descripcion, s.entidadBeneficiariaNombre, s.cantidad
    """)
    List<ResumenSegmentoDTO> findResumenByIds(@Param("ids") List<Long> ids);
}
