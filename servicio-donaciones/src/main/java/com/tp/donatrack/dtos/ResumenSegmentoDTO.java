package com.tp.donatrack.dtos;

public record ResumenSegmentoDTO(
        Long id,
        String titulo,
        String subcategoria,
        String categoria,
        String entidad,
        int cantidad
) {}