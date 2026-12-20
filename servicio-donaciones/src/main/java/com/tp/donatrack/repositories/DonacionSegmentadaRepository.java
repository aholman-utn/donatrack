package com.tp.donatrack.repositories;

import com.tp.donatrack.domain.bien.CategoriaBien;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.donacion.FotoEntrega;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DonacionSegmentadaRepository extends JpaRepository<DonacionSegmentada, Long> {
    @org.springframework.data.jpa.repository.Query("""
            select s.id from DonacionSegmentada s where s.estado = :estado
                and s.comprobanteRecepcionDonacion is not null and s.donanteId is not null
                and s.rutaLogisticaId is not null
                and (s.incentivosProcesados is null or s.incentivosProcesados = false)
            order by s.comprobanteRecepcionDonacion.fechaEntrega, s.id
            """)
    List<Long> buscarEntregasPendientes(EstadoDonacionSegmentada estado, org.springframework.data.domain.Pageable pagina);

    List<DonacionSegmentada> findByEstadoAndRutaLogisticaIdIsNullOrderByIdAsc(EstadoDonacionSegmentada estado);
    List<DonacionSegmentada> findByRutaLogisticaIdIn(java.util.Collection<String> rutas);

    /**
     * Fila liviana de un segmento para el panel de logística: solo columnas propias y la unidad de
     * la subcategoría. Evita cargar bienes, historial y comprobante (relaciones EAGER), que en la
     * base remota hacían tardar /estados más que el timeout de logística.
     */
    interface FilaLogistica {
        Long getId();
        Long getEntidadId();
        String getEntidad();
        int getCantidad();
        com.tp.commons.domain.donaciones.Unidad getUnidad();
        EstadoDonacionSegmentada getEstado();
        String getRutaId();
        java.time.LocalDateTime getLlegada();
        Long getDonacionId();
        String getDonacion();
        String getSubcategoria();
    }

    @org.springframework.data.jpa.repository.Query("""
            select s.id as id, s.entidadBeneficiariaAsignadaId as entidadId, s.entidadBeneficiariaNombre as entidad,
                   s.cantidad as cantidad, sub.unidad as unidad, s.estado as estado,
                   s.rutaLogisticaId as rutaId, s.llegadaLogistica as llegada,
                   d.id as donacionId, d.descripcion as donacion, sub.descripcion as subcategoria
            from Donacion d join d.donacionesSegmentadas s left join s.subCategoria sub
            where s.rutaLogisticaId in :rutas
            order by s.id
            """)
    List<FilaLogistica> filasPorRutas(java.util.Collection<String> rutas);

    @org.springframework.data.jpa.repository.Query("""
            select s.id as id, s.entidadBeneficiariaAsignadaId as entidadId, s.entidadBeneficiariaNombre as entidad,
                   s.cantidad as cantidad, sub.unidad as unidad, s.estado as estado,
                   s.rutaLogisticaId as rutaId, s.llegadaLogistica as llegada,
                   d.id as donacionId, d.descripcion as donacion, sub.descripcion as subcategoria
            from Donacion d join d.donacionesSegmentadas s left join s.subCategoria sub
            where s.id in :ids
            order by s.id
            """)
    List<FilaLogistica> filasPorIds(java.util.Collection<Long> ids);

    @org.springframework.data.jpa.repository.Query("""
            select s.id as id, s.entidadBeneficiariaAsignadaId as entidadId, s.entidadBeneficiariaNombre as entidad,
                   s.cantidad as cantidad, sub.unidad as unidad, s.estado as estado,
                   s.rutaLogisticaId as rutaId, s.llegadaLogistica as llegada,
                   d.id as donacionId, d.descripcion as donacion, sub.descripcion as subcategoria
            from Donacion d join d.donacionesSegmentadas s left join s.subCategoria sub
            where s.estado = :estado and s.rutaLogisticaId is null
            order by s.id
            """)
    List<FilaLogistica> filasDisponibles(EstadoDonacionSegmentada estado);

    /** Id y descripcion de la donacion de cada segmento: [idSegmento, idDonacion, descripcion]. */
    @org.springframework.data.jpa.repository.Query("""
            select s.id, d.id, d.descripcion from Donacion d join d.donacionesSegmentadas s where s.id in :ids
            """)
    List<Object[]> donacionesDeSegmentos(java.util.Collection<Long> ids);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from DonacionSegmentada s where s.id = :id")
    java.util.Optional<DonacionSegmentada> bloquear(Long id);

    List<DonacionSegmentada> findByDonanteIdAndEstado(Long donanteId, EstadoDonacionSegmentada estado);

    List<DonacionSegmentada> findByDonanteIdAndCategoriaBien(Long donanteId, CategoriaBien categoriaBien);

    List<DonacionSegmentada> findByDonanteIdAndEstadoAndCategoriaBien(Long donanteId, EstadoDonacionSegmentada estado, CategoriaBien categoriaBien);

    List<DonacionSegmentada> findByCategoriaBien(CategoriaBien categoriaBien);

    interface FotoEntregaPublicaProjection {
        Long getId();
        String getFotoUrl();
        String getSubcategoria();
        CategoriaBien getCategoria();
        String getEntidad();
        int getCantidad();
    }

    @Query("""
        SELECT
            s.id AS id,
            MIN(f.fotoUrl) AS fotoUrl,
            sc.descripcion AS subcategoria,
            s.categoriaBien AS categoria,
            s.entidadBeneficiariaNombre AS entidad,
            s.cantidad AS cantidad
        FROM DonacionSegmentada s
        JOIN s.fotosEntrega f
        LEFT JOIN s.subCategoria sc
        GROUP BY s.id, sc.descripcion, s.categoriaBien, s.entidadBeneficiariaNombre, s.cantidad
        ORDER BY s.id DESC
    """)
    List<FotoEntregaPublicaProjection> findFotosEntregasPublicas();

    Optional<DonacionSegmentada> findByComprobanteRecepcionDonacion_Id(String comprobanteId);
}
