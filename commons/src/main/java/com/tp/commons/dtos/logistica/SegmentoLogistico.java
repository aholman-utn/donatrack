package com.tp.commons.dtos.logistica;

import java.time.LocalDateTime;

/**
 * Segmento de donacion tal como lo ve el panel de logistica.
 * {@code donacionId}, {@code donacion} (descripcion de la donacion) y {@code subcategoria}
 * permiten mostrar que se entrega, no solo el numero de segmento.
 */
public record SegmentoLogistico(Long id, Long entidadId, String entidad, String direccion,
        int cantidad, String unidad, String estado, String rutaId, LocalDateTime llegada,
        Long donacionId, String donacion, String subcategoria) {}
