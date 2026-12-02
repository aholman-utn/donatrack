package com.tp.donatrack.tasks;

import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.donatrack.dtos.DonanteInactivoDTO;
import com.tp.donatrack.services.DonanteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DonantesInactivosCronTest {

    @Mock
    private NotificacionQueueClient notificaciones;
    @Mock
    private DonanteService donanteService;
    @InjectMocks
    private DonantesInactivosCron cron;

    private DonanteInactivoDTO inactivo(long id) {
        DonanteInactivoDTO dto = new DonanteInactivoDTO();
        dto.setId(id);
        dto.setContacto("donante" + id + "@mail.com");
        dto.setTipoNotificadorPreferido(TipoNotificador.EMAIL);
        dto.setUltimaInteraccion(LocalDateTime.now().minusDays(30));
        return dto;
    }

    @Test
    void avisaSoloSiLograReservarElAviso() {
        DonanteInactivoDTO yaAvisado = inactivo(1);
        DonanteInactivoDTO nuevo = inactivo(2);
        when(donanteService.obtenerDonantesSinInteraccionMasDeDias(20)).thenReturn(List.of(yaAvisado, nuevo));
        when(donanteService.reservarAvisoInactividad(eq(yaAvisado), any())).thenReturn(false);
        when(donanteService.reservarAvisoInactividad(eq(nuevo), any())).thenReturn(true);
        when(notificaciones.notificar(any(), anyString(), anyString(), anyString(), anyLong())).thenReturn(true);

        cron.enviarNotificacionDonantesInactivos();

        verify(notificaciones, never()).notificar(any(), eq("donante1@mail.com"), anyString(), anyString(), anyLong());
        verify(notificaciones).notificar(any(), eq("donante2@mail.com"), anyString(), anyString(), eq(2L));
        verify(donanteService, never()).liberarAvisoInactividad(anyLong(), any());
    }

    @Test
    void liberaLaReservaSiNoSePudoEncolar() {
        DonanteInactivoDTO donante = inactivo(3);
        when(donanteService.obtenerDonantesSinInteraccionMasDeDias(20)).thenReturn(List.of(donante));
        when(donanteService.reservarAvisoInactividad(eq(donante), any())).thenReturn(true);
        when(notificaciones.notificar(any(), anyString(), anyString(), anyString(), anyLong())).thenReturn(false);

        cron.enviarNotificacionDonantesInactivos();

        verify(donanteService).liberarAvisoInactividad(eq(3L), any());
    }

    @Test
    void liberaLaReservaSiElEncoladoFalla() {
        DonanteInactivoDTO donante = inactivo(4);
        when(donanteService.obtenerDonantesSinInteraccionMasDeDias(20)).thenReturn(List.of(donante));
        when(donanteService.reservarAvisoInactividad(eq(donante), any())).thenReturn(true);
        when(notificaciones.notificar(any(), anyString(), anyString(), anyString(), anyLong()))
                .thenThrow(new RuntimeException("RabbitMQ caido"));

        cron.enviarNotificacionDonantesInactivos();

        verify(donanteService).liberarAvisoInactividad(eq(4L), any());
    }
}
