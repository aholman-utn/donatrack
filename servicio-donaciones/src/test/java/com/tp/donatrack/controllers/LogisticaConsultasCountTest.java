package com.tp.donatrack.controllers;

import com.tp.commons.domain.donaciones.Unidad;
import com.tp.donatrack.domain.bien.Bien;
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
import com.tp.donatrack.repositories.DonacionSegmentadaRepository;
import com.tp.donatrack.repositories.EntidadBeneficiariaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La cantidad de consultas de /estados no crece con la cantidad de segmentos: antes se cargaban
 * bienes, historial y comprobante de cada uno (relaciones EAGER) y en la base remota tardaba mas
 * que el timeout de logistica.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class LogisticaConsultasCountTest {

    private static final int SEGMENTOS = 8;

    @Autowired private LogisticaDonacionesController controller;
    @Autowired private DonacionRepository donaciones;
    @Autowired private DonacionSegmentadaRepository segmentos;
    @Autowired private EntidadBeneficiariaRepository entidades;
    @Autowired private EntityManager em;
    @Autowired private EntityManagerFactory emf;

    @BeforeEach
    void setUp() {
        PersonaJuridica persona = new PersonaJuridica();
        persona.setRazonSocial("Comedor Prueba");
        Direccion direccion = new Direccion();
        direccion.setCalle1("Calle");
        direccion.setAltura(1);
        persona.setDireccion(direccion);
        Long entidadId = entidades.save(new EntidadBeneficiaria(persona)).getDatosDeEntidad().getId();
        for (int i = 0; i < SEGMENTOS; i++) {
            var sub = new SubCategoria(CategoriaBien.MOBILIARIO, "Sub" + i, Unidad.UNIDADES);
            List<Bien> bienes = new ArrayList<>();
            bienes.add(new BienDuradero("Bien" + i, "x", null, sub, EstadoBien.NUEVO));
            Donacion donacion = new Donacion(null, "D" + i, new Date(), bienes);
            DonacionSegmentada s = donacion.getDonacionesSegmentadas().getFirst();
            s.transicionar(EstadoDonacionSegmentada.ASIGNACION_REALIZADA, "Test", "Asignada");
            s.setEntidadBeneficiariaAsignadaId(entidadId);
            s.setRutaLogisticaId("panel-r");
            donaciones.save(donacion);
        }
        em.flush();
        em.clear();
    }

    @Test
    void estadosHaceUnaCantidadFijaDeConsultas() {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();

        stats.clear();
        segmentos.findByRutaLogisticaIdIn(List.of("panel-r")).forEach(s -> {
            s.getBienes().size();
            s.getHistorial().size();
        });
        long antes = stats.getPrepareStatementCount();
        em.clear();

        stats.clear();
        var resultado = controller.estados(List.of("panel-r"));
        long ahora = stats.getPrepareStatementCount();

        System.out.printf("[consultas] /estados con %d segmentos: version anterior=%d, nueva=%d%n", SEGMENTOS, antes, ahora);
        assertTrue(resultado.size() == SEGMENTOS, "devuelve todos los segmentos de la ruta");
        assertTrue(ahora <= 3, "la version nueva hace a lo sumo 3 consultas, hizo " + ahora);
        assertTrue(ahora < antes, "la version nueva hace menos consultas que la anterior");
    }
}
