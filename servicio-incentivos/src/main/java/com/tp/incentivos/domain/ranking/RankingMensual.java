package com.tp.incentivos.domain.ranking;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "ranking_mensual",
    uniqueConstraints = @UniqueConstraint(columnNames = {"anio", "mes", "donanteId"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RankingMensual {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int anio;

    @Column(nullable = false)
    private int mes;

    @Column(nullable = false)
    private Long donanteId;

    private String nombreDonante;

    @Column(nullable = false)
    private int misionesCompletadas;

    @Column(nullable = false)
    private int posicion;
}
