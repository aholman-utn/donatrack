package com.tp.donatrack.domain.donacion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "donaciones_segmentadas_fotos")
public class FotoEntrega {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_foto_entrega")
    private Long id;

    @Column(name = "foto_url", nullable = false, length = 500)
    private String fotoUrl;

    @Column(name = "fecha_carga", nullable = false)
    private LocalDateTime fechaCarga = LocalDateTime.now();

    public FotoEntrega(String fotoUrl) {
        this.fotoUrl = fotoUrl;
        this.fechaCarga = LocalDateTime.now();
    }
}