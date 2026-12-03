package com.tp.incentivos.services;

import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import com.tp.incentivos.repositories.DonanteProyeccionRepository;
import com.tp.incentivos.repositories.MisionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RachaVerificacionServiceTest {

    @Mock
    private DonanteProyeccionRepository donanteProyeccionRepository;
    @Mock
    private MisionRepository misionRepository;
    @Mock
    private IncentivosService incentivosService;

    @InjectMocks
    private RachaVerificacionService rachaService;

    @Test
    @DisplayName("Donación el 31 de marzo no pierde racha el 1 de abril")
    void donacion31MarzoNoPierdeEl1Abril() {
        DonanteProyeccion d = DonanteProyeccion.builder().donanteId(1L).progreso(50.0).build();
        rachaService.evaluarRachaEnFecha(d, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 1));
        verify(donanteProyeccionRepository, never()).save(any());
        verify(incentivosService, never()).notificarRachaPerdida(anyLong());
    }

    @Test
    @DisplayName("Abril completo sin donaciones pierde racha el 1 de mayo")
    void abrilCompletoSinDonarPierdeEl1Mayo() {
        DonanteProyeccion d = DonanteProyeccion.builder().donanteId(1L).progreso(50.0).build();
        rachaService.evaluarRachaEnFecha(d, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 5, 1));
        verify(donanteProyeccionRepository).save(argThat(saved -> saved.getProgreso() == 0.0));
        verify(incentivosService).notificarRachaPerdida(1L);
    }

    @Test
    @DisplayName("Donación en abril evita pérdida de racha al comenzar mayo")
    void donacionEnAbrilEvitaPerdidaEnMayo() {
        DonanteProyeccion d = DonanteProyeccion.builder().donanteId(1L).progreso(50.0).build();
        rachaService.evaluarRachaEnFecha(d, LocalDate.of(2026, 4, 15), LocalDate.of(2026, 5, 1));
        verify(donanteProyeccionRepository, never()).save(any());
        verify(incentivosService, never()).notificarRachaPerdida(anyLong());
    }

    @Test
    @DisplayName("Febrero en año bisiesto (29/02) no pierde racha en marzo y sí al comenzar abril")
    void febreroBisiestoRespetaMesCalendario() {
        DonanteProyeccion d = DonanteProyeccion.builder().donanteId(1L).progreso(50.0).build();
        rachaService.evaluarRachaEnFecha(d, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 3, 31));
        verify(donanteProyeccionRepository, never()).save(any());

        rachaService.evaluarRachaEnFecha(d, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 4, 1));
        verify(donanteProyeccionRepository).save(argThat(saved -> saved.getProgreso() == 0.0));
    }
}
