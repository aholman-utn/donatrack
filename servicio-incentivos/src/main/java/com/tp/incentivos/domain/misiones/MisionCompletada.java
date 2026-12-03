package com.tp.incentivos.domain.misiones;

import com.tp.commons.domain.donantes.Nivel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "misiones_completadas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MisionCompletada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long donanteId;

    private String nombreDonante;

    @Column(nullable = false)
    private Long misionId;

    private String tituloMision;

    @Convert(converter = NivelConverter.class)
    @Column(nullable = false)
    private Nivel categoria;

    @Column(nullable = false)
    private LocalDateTime fechaCompletado;
}
