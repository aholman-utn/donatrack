package com.tp.donatrack.services;

import com.tp.commons.domain.donaciones.Unidad;
import com.tp.donatrack.domain.bien.CategoriaBien;
import com.tp.donatrack.domain.bien.EstadoBien;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.persona.PersonaHumana;
import com.tp.donatrack.dtos.CrearDonacionRequest;
import com.tp.donatrack.dtos.DonacionHistorialDTO;
import com.tp.donatrack.repositories.DonacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * El detalle de una donacion devuelve, por cada donacion segmentada, sus bienes
 * con la URL de la foto (Cloudinary) cuando la tienen.
 */
@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@org.springframework.transaction.annotation.Transactional
class DonacionDetalleBienesTest {

    private static final String FOTO = "https://res.cloudinary.com/wh3gfagu/image/upload/v1796657575/rhp4wh64c92w5b2jaeoa.jpg";

    @Autowired
    private DonacionService donacionService;
    @Autowired
    private DonanteService donanteService;
    @Autowired
    private DonacionRepository donacionRepository;

    @BeforeEach
    void setUp() {
        donacionRepository.clear();
    }

    @Test
    void elDetalleIncluyeLosBienesDeCadaSegmentoConSuFoto() {
        PersonaHumana persona = new PersonaHumana("Ana", "FEMENINO", "Prueba", new Date(), 30, "30111222");
        persona.agregarMedioDeContacto("email", "ana.detalle@mail.com");
        var donante = donanteService.registrar(persona);

        CrearDonacionRequest request = new CrearDonacionRequest();
        request.setDonanteId(donante.getPersona().getId());
        request.setDescripcion("Donacion con fotos");
        request.setBienes(List.of(
                bienDuradero("Mesa", FOTO),
                bienDuradero("Silla", null)));

        Donacion creada = donacionService.registrarDonacion(request);
        DonacionHistorialDTO detalle = donacionService.obtenerPorId(creada.getId());

        var bienes = detalle.getDonacionesSegmentadas().stream()
                .flatMap(segmento -> segmento.getBienes().stream())
                .toList();
        assertEquals(2, bienes.size());

        var mesa = bienes.stream().filter(b -> "Mesa".equals(b.getNombre())).findFirst().orElseThrow();
        assertEquals(FOTO, mesa.getFoto());
        assertEquals("DURADERO", mesa.getTipo());
        assertEquals("NUEVO", mesa.getEstadoBien());

        var silla = bienes.stream().filter(b -> "Silla".equals(b.getNombre())).findFirst().orElseThrow();
        assertNull(silla.getFoto());
    }

    private CrearDonacionRequest.BienRequest bienDuradero(String nombre, String foto) {
        CrearDonacionRequest.BienRequest bien = new CrearDonacionRequest.BienRequest();
        bien.setTipo("DURADERO");
        bien.setNombre(nombre);
        bien.setDescripcion(nombre + " de madera");
        bien.setFoto(foto);
        bien.setEstadoBien(EstadoBien.NUEVO);
        CrearDonacionRequest.SubCategoriaRequest sub = new CrearDonacionRequest.SubCategoriaRequest();
        sub.setCategoria(CategoriaBien.MOBILIARIO);
        sub.setDescripcion("Muebles");
        sub.setUnidad(Unidad.UNIDADES);
        bien.setSubCategoria(sub);
        return bien;
    }
}
