package com.tp.incentivos.domain.proyecciones;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "metricas_donante_proyeccion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetricasDonanteProyeccion {

    @Id
    private Long donanteId;

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String payloadJson;
}
