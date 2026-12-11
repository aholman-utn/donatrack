package com.tp.donatrack.controllers;

import com.tp.commons.domain.donaciones.Unidad;
import com.tp.commons.dtos.logistica.SegmentoLogistico;
import com.tp.donatrack.domain.bien.BienDuradero;
import com.tp.donatrack.domain.bien.CategoriaBien;
import com.tp.donatrack.domain.bien.EstadoBien;
import com.tp.donatrack.domain.bien.SubCategoria;
import com.tp.donatrack.domain.donacion.Donacion;
import com.tp.donatrack.domain.donacion.DonacionSegmentada;
import com.tp.donatrack.domain.donacion.EstadoDonacionSegmentada;
import com.tp.donatrack.domain.entidad.EntidadBeneficiaria;
import com.tp.donatrack.domain.persona.PersonaJuridica;
import com.tp.donatrack.domain.ubicacion.Direccion;
import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.EntidadBeneficiariaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * /interno/logistica/estados y /disponibles usan consultas livianas (sin cargar bienes,
 * historial ni comprobante). Deben devolver los mismos datos que antes.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LogisticaDonacionesControllerTest {

    @Autowired private LogisticaDonacionesController controller;
    @Autowired private DonacionRepository donaciones;
    @Autowired private EntidadBeneficiariaRepository entidades;
    @Autowired private EntityManager em;

    private Long entidadId;
    private Long enRuta;
    private Long disponible;
    private Long sinEntidad;

    @BeforeEach
    void setUp() {
        PersonaJuridica persona = new PersonaJuridica();
        persona.setRazonSocial("Comedor Prueba");
        Direccion direccion = new Direccion();
        direccion.setCalle1("Av. Siempre Viva");
        direccion.setAltura(742);
        persona.setDireccion(direccion);
        EntidadBeneficiaria entidad = entidades.save(new EntidadBeneficiaria(persona));
        entidadId = entidad.getDatosDeEntidad().getId();

        enRuta = segmento("Sillas", 4, s -> {
            asignar(s);
            s.setRutaLogisticaId("panel-ruta-1");
        });
        disponible = segmento("Mesas", 2, this::asignar);
        sinEntidad = segmento("Camas", 1, s -> s.transicionar(EstadoDonacionSegmentada.ASIGNACION_REALIZADA, "Test", "Asignada"));
        em.flush();
        em.clear();
    }

    @Test
    void estadosDevuelveLosSegmentosDeLaRutaConDireccionYUnidad() {
        List<SegmentoLogistico> resultado = controller.estados(List.of("panel-ruta-1", "panel-inexistente"));

        assertEquals(1, resultado.size());
        SegmentoLogistico s = resultado.getFirst();
        assertEquals(enRuta, s.id());
        assertEquals(entidadId, s.entidadId());
        assertEquals("Comedor Prueba", s.entidad());
        assertEquals("Av. Siempre Viva 742", s.direccion());
        assertEquals(4, s.cantidad());
        assertEquals("UNIDADES", s.unidad());
        assertEquals("ASIGNACION_REALIZADA", s.estado());
        assertEquals("panel-ruta-1", s.rutaId());
        assertNull(s.llegada());
        assertEquals("Donacion Sillas", s.donacion(), "muestra la descripcion de la donacion, no solo el id");
        assertEquals("Sillas", s.subcategoria());
        assertNotNull(s.donacionId());
    }

    @Test
    void reservarTambienDevuelveDonacionYSubcategoria() {
        List<SegmentoLogistico> resultado = controller.reservar("panel-ruta-2", List.of(disponible));

        assertEquals(1, resultado.size());
        assertEquals("Donacion Mesas", resultado.getFirst().donacion());
        assertEquals("Mesas", resultado.getFirst().subcategoria());
        assertNotNull(resultado.getFirst().donacionId());
    }

    @Test
    void estadosConListaVaciaNoConsulta() {
        assertTrue(controller.estados(List.of()).isEmpty());
    }

    @Test
    void disponiblesSoloIncluyeAsignadosSinRutaYConDireccion() {
        List<Long> ids = controller.disponibles().stream().map(SegmentoLogistico::id).toList();

        assertTrue(ids.contains(disponible), "el segmento asignado, sin ruta y con direccion esta disponible");
        assertFalse(ids.contains(enRuta), "un segmento que ya tiene ruta no esta disponible");
        assertFalse(ids.contains(sinEntidad), "sin entidad no hay direccion de entrega");
    }

    private Long segmento(String sub, int cantidad, java.util.function.Consumer<DonacionSegmentada> preparar) {
        var subcategoria = new SubCategoria(CategoriaBien.MOBILIARIO, sub, Unidad.UNIDADES);
        var bienes = new java.util.ArrayList<com.tp.donatrack.domain.bien.Bien>();
        for (int i = 0; i < cantidad; i++) {
            bienes.add(new BienDuradero(sub, "Prueba", null, subcategoria, EstadoBien.NUEVO));
        }
        Donacion donacion = new Donacion(null, "Donacion " + sub, new Date(), bienes);
        DonacionSegmentada segmento = donacion.getDonacionesSegmentadas().getFirst();
        preparar.accept(segmento);
        donaciones.save(donacion);
        return segmento.getId();
    }

    private void asignar(DonacionSegmentada s) {
        s.transicionar(EstadoDonacionSegmentada.ASIGNACION_REALIZADA, "Test", "Asignada");
        s.setEntidadBeneficiariaAsignadaId(entidadId);
        s.setEntidadBeneficiariaNombre("Comedor Prueba");
    }
}
