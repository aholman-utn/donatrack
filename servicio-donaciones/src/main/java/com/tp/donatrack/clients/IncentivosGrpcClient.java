package com.tp.donatrack.clients;

import com.tp.commons.config.ServiceToken;
import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.domain.incentivos.Insignia;
import com.tp.commons.dtos.incentivos.EvaluacionMisionResponseDTO;
import com.tp.commons.grpc.incentivos.*;
import com.tp.commons.grpc.security.GrpcJwtClientInterceptor;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class IncentivosGrpcClient {

    private final ManagedChannel channel;
    private final ServicioIncentivosGrpc.ServicioIncentivosBlockingStub stub;

    public IncentivosGrpcClient(
            ServiceToken serviceToken,
            @Value("${services.incentivos.grpc.host:localhost}") String host,
            @Value("${services.incentivos.grpc.port:9081}") int port) {
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .intercept(new GrpcJwtClientInterceptor(serviceToken, "DONACIONES_INCENTIVOS"))
                .build();
        this.stub = ServicioIncentivosGrpc.newBlockingStub(channel);
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }

    public EvaluacionMisionResponseDTO evaluarEventoDonacion(EvaluarEventoDonacionRequest request) {
        EvaluacionMisionResponse resp = stub
                .withDeadlineAfter(5, TimeUnit.SECONDS)
                .evaluarEventoDonacion(request);

        Nivel nuevoNivel = null;
        if (resp.hasNuevoNivel()) {
            nuevoNivel = switch (resp.getNuevoNivel()) {
                case COLABORADOR -> Nivel.COLABORADOR;
                case SOSTENEDOR -> Nivel.SOSTENEDOR;
                case TRANSFORMADOR -> Nivel.TRANSFORMADOR;
                default -> null;
            };
        }

        Insignia insignia = null;
        if (resp.hasInsigniaGanada()) {
            insignia = new Insignia(
                    resp.getInsigniaGanada().getTitulo(),
                    resp.getInsigniaGanada().getDescripcion(),
                    null);
        }

        return EvaluacionMisionResponseDTO.builder()
                .misionCumplida(resp.getMisionCumplida())
                .nuevoProgreso(resp.getNuevoProgreso())
                .siguienteMisionId(resp.hasSiguienteMisionId() ? resp.getSiguienteMisionId() : null)
                .subioDeCategoria(resp.getSubioDeCategoria())
                .nuevoNivel(nuevoNivel)
                .insigniaGanada(insignia)
                .build();
    }

    public boolean actualizarDatosDonante(ActualizarDatosDonanteRequest request) {
        return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .actualizarDatosDonante(request)
                .getOk();
    }

    public boolean sincronizarMetricasDonante(SincronizarMetricasRequest request) {
        return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .sincronizarMetricasDonante(request)
                .getOk();
    }
}
