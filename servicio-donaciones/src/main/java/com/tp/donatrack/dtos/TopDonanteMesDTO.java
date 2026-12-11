package com.tp.donatrack.dtos;

/**
 * DTO público para exponer el primer puesto (o empates) del Top Donante del Mes.
 * No incluye identificadores internos ni datos de contacto.
 */
public record TopDonanteMesDTO(
        String nombreDonante,
        long cantidadDonaciones,
        int anio,
        int mes
) {}
