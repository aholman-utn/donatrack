package com.tp.incentivos.clients;

import com.tp.commons.config.ServiceToken;
import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.grpc.incentivos.ActualizarPerfilGamificacionRequest;
import com.tp.commons.grpc.incentivos.NivelProto;
import com.tp.commons.grpc.incentivos.ServicioDonacionesGrpc;
import com.tp.commons.grpc.security.GrpcJwtClientInterceptor;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DonacionesGrpcClient {

    private static final Logger logger = LoggerFactory.getLogger(DonacionesGrpcClient.class);

    private final ManagedChannel channel;
    private final ServicioDonacionesGrpc.ServicioDonacionesBlockingStub stub;

    public DonacionesGrpcClient(
            ServiceToken serviceToken,
            @Value("${services.donaciones.grpc.host:localhost}") String host,
            @Value("${services.donaciones.grpc.port:9080}") int port) {
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .intercept(new GrpcJwtClientInterceptor(serviceToken, "INCENTIVOS_DONACIONES"))
                .build();
        this.stub = ServicioDonacionesGrpc.newBlockingStub(channel);
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }

    public boolean actualizarPerfilGamificacion(Long donanteId, Long misionActualId, double progreso, Nivel nivel) {
        ActualizarPerfilGamificacionRequest.Builder req = ActualizarPerfilGamificacionRequest.newBuilder()
                .setDonanteId(donanteId)
                .setProgreso(progreso);
        if (misionActualId != null) {
            req.setMisionActualId(misionActualId);
        }
        if (nivel != null) {
            req.setNivel(NivelProto.valueOf(nivel.getNombre().toUpperCase()));
        }

        boolean ok = stub.actualizarPerfilGamificacionDonante(req.build()).getOk();
        logger.info("[gRPC-Client Incentivos] Enviado ActualizarPerfilGamificacionDonante a Donaciones donanteId={} progreso={} resultado={}",
                donanteId, progreso, ok);
        return ok;
    }
}
