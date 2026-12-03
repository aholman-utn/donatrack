package com.tp.donatrack.grpc;

import com.tp.commons.domain.donantes.Nivel;
import com.tp.commons.grpc.incentivos.AckResponse;
import com.tp.commons.grpc.incentivos.ActualizarPerfilGamificacionRequest;
import com.tp.commons.grpc.incentivos.ServicioDonacionesGrpc;
import com.tp.commons.grpc.security.GrpcJwtServerInterceptor;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.repositories.DonanteRepository;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class DonacionesGrpcService extends ServicioDonacionesGrpc.ServicioDonacionesImplBase {

    private static final Logger logger = LoggerFactory.getLogger(DonacionesGrpcService.class);

    private final DonanteRepository donanteRepository;
    private final int grpcPort;
    private final String jwtSecret;
    private Server server;

    public DonacionesGrpcService(
            DonanteRepository donanteRepository,
            @Value("${grpc.server.port:9080}") int grpcPort,
            @Value("${jwt.secret}") String jwtSecret) {
        this.donanteRepository = donanteRepository;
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
                        new GrpcJwtServerInterceptor(jwtSecret, "INCENTIVOS_DONACIONES")))
                .build()
                .start();
        logger.info("Servidor gRPC de Donaciones iniciado en puerto {}", grpcPort);
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    @Override
    public void actualizarPerfilGamificacionDonante(
            ActualizarPerfilGamificacionRequest request,
            StreamObserver<AckResponse> responseObserver) {
        try {
            Donante donante = donanteRepository.findByIdOrNull(request.getDonanteId());
            if (donante == null) {
                responseObserver.onError(Status.NOT_FOUND
                        .withDescription("Donante no encontrado: " + request.getDonanteId())
                        .asRuntimeException());
                return;
            }

            var perfil = donante.getPerfil();
            perfil.setProgreso(request.getProgreso());
            if (request.hasMisionActualId()) {
                perfil.setMisionActualId(request.getMisionActualId());
            }
            Nivel nuevoNivel = switch (request.getNivel()) {
                case COLABORADOR -> Nivel.COLABORADOR;
                case SOSTENEDOR -> Nivel.SOSTENEDOR;
                case TRANSFORMADOR -> Nivel.TRANSFORMADOR;
                default -> null;
            };
            if (nuevoNivel != null) {
                perfil.setNivelDonante(nuevoNivel);
            }
            donanteRepository.update(donante);

            logger.info("[gRPC-Server Donaciones] Recibido ActualizarPerfilGamificacionDonante de Incentivos donanteId={} progreso={}",
                    request.getDonanteId(), request.getProgreso());

            responseObserver.onNext(AckResponse.newBuilder().setOk(true).build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            logger.error("[gRPC-Server Donaciones] Error en ActualizarPerfilGamificacionDonante: {}", e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }
}
