package com.tp.incentivos.domain.proyecciones;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.incentivos.domain.misiones.NivelConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "eventos_donacion_procesados")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventoDonacionProcesado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false)
    private String tipoEvento;

    @Column(nullable = false)
    private Long donanteId;

    @Column(nullable = false)
    private LocalDateTime fechaProcesamiento;

    private boolean misionCumplida;
    private double nuevoProgreso;
    private Long siguienteMisionId;
    private boolean subioDeCategoria;

    @Convert(converter = NivelConverter.class)
    private Nivel nuevoNivel;

    private String insigniaTitulo;
    private String insigniaDescripcion;

    private boolean notificacionDespachada;
    private boolean n8nPublicado;
}
