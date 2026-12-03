package com.tp.incentivos.grpc;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.grpc.incentivos.*;
import com.tp.commons.grpc.security.GrpcJwtServerInterceptor;
import com.tp.incentivos.services.IncentivosService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class IncentivosGrpcService extends ServicioIncentivosGrpc.ServicioIncentivosImplBase {

    private static final Logger logger = LoggerFactory.getLogger(IncentivosGrpcService.class);

    private final IncentivosService incentivosService;
    private final int grpcPort;
    private final String jwtSecret;
    private Server server;

    public IncentivosGrpcService(
            IncentivosService incentivosService,
            @Value("${grpc.server.port:9081}") int grpcPort,
            @Value("${jwt.secret}") String jwtSecret) {
        this.incentivosService = incentivosService;
        this.grpcPort = grpcPort;
        this.jwtSecret = jwtSecret;
    }

    @PostConstruct
    public void start() throws IOException {
        if (grpcPort <= 0) {
            return;
        }
        server = ServerBuilder.forPort(grpcPort)
                .addService(ServerInterceptors.intercept(
                        this,
                        new GrpcJwtServerInterceptor(jwtSecret, "DONACIONES_INCENTIVOS")))
                .build()
                .start();
        logger.info("Servidor gRPC de Incentivos iniciado en puerto {}", grpcPort);
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    @Override
    public void evaluarEventoDonacion(
            EvaluarEventoDonacionRequest request,
            StreamObserver<EvaluacionMisionResponse> responseObserver) {
        try {
            var dto = incentivosService.procesarEventoDonacion(request);
            EvaluacionMisionResponse.Builder builder = EvaluacionMisionResponse.newBuilder()
                    .setMisionCumplida(dto.isMisionCumplida())
                    .setNuevoProgreso(dto.getNuevoProgreso() != null ? dto.getNuevoProgreso() : 0.0)
                    .setSubioDeCategoria(dto.isSubioDeCategoria());

            if (dto.getSiguienteMisionId() != null) {
                builder.setSiguienteMisionId(dto.getSiguienteMisionId());
            }
            if (dto.getNuevoNivel() != null) {
                builder.setNuevoNivel(toNivelProto(dto.getNuevoNivel()));
            }
            if (dto.getInsigniaGanada() != null) {
                InsigniaProto.Builder ins = InsigniaProto.newBuilder()
                        .setTitulo(dto.getInsigniaGanada().getTitulo() != null ? dto.getInsigniaGanada().getTitulo() : "")
                        .setDescripcion(dto.getInsigniaGanada().getDescripcion() != null ? dto.getInsigniaGanada().getDescripcion() : "");
                builder.setInsigniaGanada(ins.build());
            }

            responseObserver.onNext(builder.build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            logger.error("Error en EvaluarEventoDonacion: {}", e.getMessage(), e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void actualizarDatosDonante(
            ActualizarDatosDonanteRequest request,
            StreamObserver<AckResponse> responseObserver) {
        try {
            incentivosService.actualizarDatosDonante(request);
            responseObserver.onNext(AckResponse.newBuilder().setOk(true).build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            logger.error("Error en ActualizarDatosDonante: {}", e.getMessage(), e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void sincronizarMetricasDonante(
            SincronizarMetricasRequest request,
            StreamObserver<AckResponse> responseObserver) {
        try {
            incentivosService.sincronizarMetricasDonante(request);
            responseObserver.onNext(AckResponse.newBuilder().setOk(true).build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            logger.error("Error en SincronizarMetricasDonante: {}", e.getMessage(), e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private NivelProto toNivelProto(Nivel nivel) {
        if (nivel == null) return NivelProto.NIVEL_UNSPECIFIED;
        return NivelProto.valueOf(nivel.getNombre().toUpperCase());
    }
}
