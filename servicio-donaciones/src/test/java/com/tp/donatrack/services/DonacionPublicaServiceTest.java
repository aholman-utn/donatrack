package com.tp.donatrack.services;

import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.domain.persona.PersonaHumana;
import com.tp.donatrack.dtos.TopDonanteMesDTO;
import com.tp.donatrack.repositories.DonacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DonacionPublicaServiceTest {

    private static final ZoneId ZONA_ARG = ZoneId.of("America/Argentina/Buenos_Aires");

    @Mock
    private DonacionRepository donacionRepository;

    @Mock
    private EntidadBeneficiariaService entidadBeneficiariaService;

    @Test
    void topDonanteDelMes_calculaLimitesDeMesEnZonaArgentinaYDevuelveGanadoresEmpatados() {
        Clock clockFijo = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZONA_ARG);
        DonacionPublicaService service = new DonacionPublicaService(
                donacionRepository, entidadBeneficiariaService, clockFijo);

        Donante d1 = donanteConNombre("Ana", "Gomez");
        Donante d2 = donanteConNombre("Luis", "Perez");
        Donante d3 = donanteConNombre("Maria", "Lopez");

        when(donacionRepository.contarDonacionesPorDonanteEnPeriodo(any(Date.class), any(Date.class)))
                .thenReturn(List.of(
                        new Object[]{d1, 5L},
                        new Object[]{d2, 5L},
                        new Object[]{d3, 2L}
                ));

        List<TopDonanteMesDTO> resultado = service.topDonanteDelMes();

        ArgumentCaptor<Date> inicioCaptor = ArgumentCaptor.forClass(Date.class);
        ArgumentCaptor<Date> finCaptor = ArgumentCaptor.forClass(Date.class);
        verify(donacionRepository).contarDonacionesPorDonanteEnPeriodo(inicioCaptor.capture(), finCaptor.capture());

        assertEquals(Instant.parse("2026-12-01T03:00:00Z"), inicioCaptor.getValue().toInstant());
        assertEquals(Instant.parse("2027-01-01T03:00:00Z"), finCaptor.getValue().toInstant());

        assertEquals(2, resultado.size());
        assertEquals(new TopDonanteMesDTO("Ana Gomez", 5L, 2026, 12), resultado.get(0));
        assertEquals(new TopDonanteMesDTO("Luis Perez", 5L, 2026, 12), resultado.get(1));
    }

    @Test
    void topDonanteDelMes_sinDonaciones_devuelveListaVacia() {
        Clock clockFijo = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZONA_ARG);
        DonacionPublicaService service = new DonacionPublicaService(
                donacionRepository, entidadBeneficiariaService, clockFijo);

        when(donacionRepository.contarDonacionesPorDonanteEnPeriodo(any(Date.class), any(Date.class)))
                .thenReturn(List.of());

        List<TopDonanteMesDTO> resultado = service.topDonanteDelMes();

        assertTrue(resultado.isEmpty());
    }

    @Test
    void topDonanteDelMes_donanteSinPersona_devuelveDonanteAnonimo() {
        Clock clockFijo = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZONA_ARG);
        DonacionPublicaService service = new DonacionPublicaService(
                donacionRepository, entidadBeneficiariaService, clockFijo);

        Donante anonimo = new Donante();
        when(donacionRepository.contarDonacionesPorDonanteEnPeriodo(any(Date.class), any(Date.class)))
                .thenReturn(List.<Object[]>of(new Object[]{anonimo, 3L}));

        List<TopDonanteMesDTO> resultado = service.topDonanteDelMes();

        assertEquals(1, resultado.size());
        assertEquals("Donante Anónimo", resultado.get(0).nombreDonante());
        assertEquals(3L, resultado.get(0).cantidadDonaciones());
    }

    private Donante donanteConNombre(String nombre, String apellido) {
        PersonaHumana ph = new PersonaHumana();
        ph.setNombre(nombre);
        ph.setApellido(apellido);
        return new Donante(ph);
    }
}
