package com.tp.commons.dtos.logistica;

import java.util.List;

/** Historial de estados de un segmento, visto desde Logística. */
public record TrazaSegmentoLogistico(Long segmentoId, List<Evento> eventos) {
    public record Evento(String estadoAnterior, String estadoNuevo, String fecha, String descripcion) {}
}
