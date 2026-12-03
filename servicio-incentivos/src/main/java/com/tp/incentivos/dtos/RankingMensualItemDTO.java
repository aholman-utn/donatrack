package com.tp.incentivos.dtos;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RankingMensualItemDTO {
    private int anio;
    private int mes;
    private int posicion;
    private Long donanteId;
    private String nombreDonante;
    private int misionesCompletadas;
    private boolean destacado;
}
