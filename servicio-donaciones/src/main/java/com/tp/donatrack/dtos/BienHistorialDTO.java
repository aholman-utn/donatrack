package com.tp.donatrack.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

/**
 * Bien de una donacion segmentada, para el detalle de la donacion.
 * {@code foto} es la URL publica (Cloudinary) y puede ser null.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BienHistorialDTO {
    private Long id;
    private String nombre;
    private String descripcion;
    private String foto;
    /** DURADERO o PERECEDERO. */
    private String tipo;
    /** Solo para bienes duraderos (NUEVO o USADO). */
    private String estadoBien;
    /** Solo para bienes perecederos. */
    private Date fechaVencimiento;
}
