package com.tp.incentivos.domain.proyecciones;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.incentivos.domain.misiones.NivelConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "donantes_proyeccion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DonanteProyeccion {

    @Id
    private Long donanteId;

    private String nombreDonante;

    @Enumerated(EnumType.STRING)
    private TipoNotificador medioContacto;

    private String destinatarioContacto;

    private Long idPersona;

    @Convert(converter = NivelConverter.class)
    @Column(nullable = false)
    @Builder.Default
    private Nivel nivel = Nivel.COLABORADOR;

    @Column(nullable = false)
    @Builder.Default
    private Long misionActualId = 1L;

    @Column(nullable = false)
    @Builder.Default
    private double progreso = 0.0;

    private LocalDate fechaUltimaDonacion;
}
