package com.tp.donatrack.services;

import com.tp.commons.dtos.incentivos.EvaluacionMisionResponseDTO;
import com.tp.commons.dtos.incentivos.IndicadoresDonanteDTO;
import com.tp.commons.grpc.incentivos.EvaluarEventoDonacionRequest;
import com.tp.commons.grpc.incentivos.IndicadoresDonanteProto;
import com.tp.commons.grpc.incentivos.TipoEventoDonacionProto;
import com.tp.donatrack.clients.IncentivosGrpcClient;
import com.tp.donatrack.domain.donacion.DonacionEntregadaEvent;
import com.tp.donatrack.domain.donacion.DonacionEventPublisher;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.repositories.DonacionRepository;
import com.tp.donatrack.repositories.DonanteRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class HttpDonacionEventPublisher implements DonacionEventPublisher {

    private final IncentivosGrpcClient incentivosGrpcClient;
    private final DonanteRepository donanteRepository;
    private final DonanteService donanteService;
    private final DonacionRepository donacionRepository;

    public HttpDonacionEventPublisher(
            IncentivosGrpcClient incentivosGrpcClient,
            DonanteRepository donanteRepository,
            DonanteService donanteService,
            DonacionRepository donacionRepository) {
        this.incentivosGrpcClient = incentivosGrpcClient;
        this.donanteRepository = donanteRepository;
        this.donanteService = donanteService;
        this.donacionRepository = donacionRepository;
    }

    @Override
    public void publicar(DonacionEntregadaEvent event) {
        evaluarEntregaPorSegmento(event.dto().getDonanteId(), event.dto().getDonacionSegmentadaId(), event.dto().getNombreDonante());
    }

    public void evaluarEntrega(Donante donante, Long segmentoId) {
        evaluarEntregaPorSegmento(donante.getId(), segmentoId, donante.getNombreCompleto());
    }

    private void evaluarEntregaPorSegmento(Long donanteId, Long segmentoId, String nombreDonante) {
        var segmentada = donacionRepository.findSegmentadaById(segmentoId);
        IndicadoresDonanteDTO ind = donanteService.calcularIndicadores(
                donanteId,
                segmentada,
                List.of("CANTIDAD_BIENES", "MESES_CONSECUTIVOS", "CATEGORIAS_DISTINTAS", "ENTREGAS_EXITOSAS_TOTALES"));

        EvaluarEventoDonacionRequest request = EvaluarEventoDonacionRequest.newBuilder()
                .setEventId("entrega-conf-" + segmentoId)
                .setTipoEvento(TipoEventoDonacionProto.ENTREGA_CONFIRMADA)
                .setDonanteId(donanteId)
                .setDonacionSegmentadaId(segmentoId)
                .setFechaEvento(LocalDate.now().toString())
                .setNombreDonante(nombreDonante != null ? nombreDonante : "")
                .setIndicadores(IndicadoresDonanteProto.newBuilder()
                        .setCantidadBienesTotal(ind.getCantidadBienesTotal() != null ? ind.getCantidadBienesTotal() : 0)
                        .setCantidadCategoriasUnicas(ind.getCantidadCategoriasUnicas() != null ? ind.getCantidadCategoriasUnicas() : 0)
                        .setMesesConsecutivosRacha(ind.getMesesConsecutivosRacha() != null ? ind.getMesesConsecutivosRacha() : 0)
                        .setCantidadDonacionesEntregadas(ind.getCantidadDonacionesEntregadas() != null ? ind.getCantidadDonacionesEntregadas() : 0)
                        .build())
                .build();

        EvaluacionMisionResponseDTO respuesta = incentivosGrpcClient.evaluarEventoDonacion(request);
        org.slf4j.LoggerFactory.getLogger(HttpDonacionEventPublisher.class)
                .info("[gRPC] EvaluarEventoDonacion tipo=ENTREGA_CONFIRMADA donanteId={} segmentoId={} misionCumplida={}",
                        donanteId, segmentoId, respuesta.isMisionCumplida());
        aplicarEvaluacion(donanteId, respuesta);
    }

    private void aplicarEvaluacion(Long donanteId, EvaluacionMisionResponseDTO respuesta) {
        Donante donante = donanteRepository.findByIdOrNull(donanteId);
        if (donante == null) throw new IllegalStateException("No se encontró el donante de la entrega");
        var perfil = donante.getPerfil();
        if (respuesta.getInsigniaGanada() != null) {
            perfil.getInsigniasGanadas().add(respuesta.getInsigniaGanada().getTitulo());
        }
        if (respuesta.isMisionCumplida()) {
            perfil.setTotalMisionesCompletadas(perfil.getTotalMisionesCompletadas() + 1);
        }
        if (respuesta.isSubioDeCategoria() && respuesta.getNuevoNivel() != null) {
            perfil.setNivelDonante(respuesta.getNuevoNivel());
        }
        perfil.setProgreso(respuesta.getNuevoProgreso());
        perfil.setMisionActualId(respuesta.getSiguienteMisionId());
        donanteRepository.update(donante);
    }
}
