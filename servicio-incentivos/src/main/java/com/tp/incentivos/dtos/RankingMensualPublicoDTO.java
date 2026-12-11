package com.tp.incentivos.dtos;

/**
 * DTO público para exponer el Top 3 del último ranking mensual cerrado
 * en el portal público, sin identificadores internos.
 */
public record RankingMensualPublicoDTO(
        int anio,
        int mes,
        int posicion,
        String nombreDonante,
        long misionesCompletadas
) {}
