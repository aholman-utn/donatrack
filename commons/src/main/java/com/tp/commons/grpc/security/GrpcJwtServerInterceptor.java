package com.tp.commons.grpc.security;

import io.grpc.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

public class GrpcJwtServerInterceptor implements ServerInterceptor {

    private final NimbusJwtDecoder decoder;
    private final String expectedScope;

    public GrpcJwtServerInterceptor(String jwtSecret, String expectedScope) {
        SecretKeySpec key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.decoder = NimbusJwtDecoder.withSecretKey(key).build();
        this.expectedScope = expectedScope;
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {
        String authHeader = headers.get(GrpcJwtClientInterceptor.AUTHORIZATION_KEY);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            call.close(Status.UNAUTHENTICATED.withDescription("Token Bearer ausente"), new Metadata());
            return new ServerCall.Listener<>() {};
        }

        String token = authHeader.substring(7);
        try {
            Jwt jwt = decoder.decode(token);
            String scope = jwt.getClaimAsString("scope");
            if (expectedScope != null && !expectedScope.equals(scope)) {
                call.close(Status.PERMISSION_DENIED.withDescription("Scope inválido"), new Metadata());
                return new ServerCall.Listener<>() {};
            }
            return next.startCall(call, headers);
        } catch (JwtException e) {
            call.close(Status.UNAUTHENTICATED.withDescription("Token JWT inválido o expirado"), new Metadata());
            return new ServerCall.Listener<>() {};
        }
    }
}
