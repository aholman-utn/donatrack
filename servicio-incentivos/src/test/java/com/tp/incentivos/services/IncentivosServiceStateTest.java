package com.tp.incentivos.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.commons.dtos.incentivos.EvaluacionMisionResponseDTO;
import com.tp.commons.grpc.incentivos.EvaluarEventoDonacionRequest;
import com.tp.commons.grpc.incentivos.IndicadoresDonanteProto;
import com.tp.commons.grpc.incentivos.TipoEventoDonacionProto;
import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.incentivos.clients.InsigniasRestClient;
import com.tp.incentivos.domain.misiones.Mision;
import com.tp.incentivos.domain.misiones.MisionRacha;
import com.tp.incentivos.domain.proyecciones.DonanteProyeccion;
import com.tp.incentivos.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class IncentivosServiceStateTest {

    private IncentivosService incentivosService;
    private DonanteProyeccionRepository donanteProyeccionRepository;

    @BeforeEach
    public void setUp() {
        MisionRepository misionRepository = mock(MisionRepository.class);
        Mision misionUltima = new MisionRacha(1, "Mision Final", "Ultima");
        misionUltima.setId(3L);
        misionUltima.setOrden(3);

        when(misionRepository.findById(any(Nivel.class), eq(3L))).thenReturn(Optional.of(misionUltima));
        when(misionRepository.findSiguiente(any(Nivel.class), eq(3L))).thenReturn(Optional.empty());

        donanteProyeccionRepository = mock(DonanteProyeccionRepository.class);
        when(donanteProyeccionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        EventoDonacionProcesadoRepository eventoRepo = mock(EventoDonacionProcesadoRepository.class);
        when(eventoRepo.findByEventId(any())).thenReturn(Optional.empty());
        when(eventoRepo.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        InsigniasRestClient insigniasStub = new InsigniasRestClient(null, "http://dummy", "") {
            @Override
            public void notificarInsigniaObtenida(String donante, String titulo, String descripcion) {}
        };

        NotificacionQueueClient notificacionStub = new NotificacionQueueClient(null) {
            @Override
            public boolean notificar(TipoNotificador tipo, String destinatario, String mensaje, String asunto, Long personaId) {
                return true;
            }
        };

        incentivosService = new IncentivosService(
                misionRepository,
                mock(MisionCompletadaRepository.class),
                donanteProyeccionRepository,
                mock(MetricasDonanteProyeccionRepository.class),
                eventoRepo,
                insigniasStub,
                notificacionStub,
                new ObjectMapper());
    }

    private EvaluarEventoDonacionRequest crearRequest(String eventId) {
        return EvaluarEventoDonacionRequest.newBuilder()
                .setEventId(eventId)
                .setTipoEvento(TipoEventoDonacionProto.DONACION_REGISTRADA)
                .setDonanteId(1L)
                .setDonacionId(10L)
                .setFechaEvento("2026-12-01")
                .setNombreDonante("Juan Perez")
                .setIndicadores(IndicadoresDonanteProto.newBuilder()
                        .setCantidadBienesTotal(100)
                        .setMesesConsecutivosRacha(12)
                        .setCantidadCategoriasUnicas(10)
                        .setCantidadDonacionesEntregadas(100)
                        .build())
                .build();
    }

    @Test
    @DisplayName("Donante COLABORADOR al completar la última misión asciende polimórficamente a SOSTENEDOR")
    public void testColaboradorAsciendeASostenedor() {
        when(donanteProyeccionRepository.findById(1L)).thenReturn(Optional.of(
                DonanteProyeccion.builder().donanteId(1L).nivel(Nivel.COLABORADOR).misionActualId(3L).build()));

        EvaluacionMisionResponseDTO resp = incentivosService.procesarEventoDonacion(crearRequest("ev-1"));

        assertTrue(resp.isMisionCumplida());
        assertTrue(resp.isSubioDeCategoria());
        assertEquals(Nivel.SOSTENEDOR, resp.getNuevoNivel());
        assertEquals(1L, resp.getSiguienteMisionId());
    }

    @Test
    @DisplayName("Donante SOSTENEDOR al completar la última misión asciende polimórficamente a TRANSFORMADOR")
    public void testSostenedorAsciendeATransformador() {
        when(donanteProyeccionRepository.findById(1L)).thenReturn(Optional.of(
                DonanteProyeccion.builder().donanteId(1L).nivel(Nivel.SOSTENEDOR).misionActualId(3L).build()));

        EvaluacionMisionResponseDTO resp = incentivosService.procesarEventoDonacion(crearRequest("ev-2"));

        assertTrue(resp.isMisionCumplida());
        assertTrue(resp.isSubioDeCategoria());
        assertEquals(Nivel.TRANSFORMADOR, resp.getNuevoNivel());
        assertEquals(1L, resp.getSiguienteMisionId());
    }

    @Test
    @DisplayName("Donante TRANSFORMADOR al completar la última misión no tiene siguiente nivel (techo de progresión)")
    public void testTransformadorNoAsciende() {
        when(donanteProyeccionRepository.findById(1L)).thenReturn(Optional.of(
                DonanteProyeccion.builder().donanteId(1L).nivel(Nivel.TRANSFORMADOR).misionActualId(3L).build()));

        EvaluacionMisionResponseDTO resp = incentivosService.procesarEventoDonacion(crearRequest("ev-3"));

        assertTrue(resp.isMisionCumplida());
        assertFalse(resp.isSubioDeCategoria());
        assertEquals(Nivel.TRANSFORMADOR, resp.getNuevoNivel());
        assertNull(resp.getSiguienteMisionId());
    }
}
