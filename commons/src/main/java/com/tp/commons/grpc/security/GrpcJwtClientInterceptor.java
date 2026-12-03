package com.tp.commons.grpc.security;

import com.tp.commons.config.ServiceToken;
import io.grpc.*;

public class GrpcJwtClientInterceptor implements ClientInterceptor {

    public static final Metadata.Key<String> AUTHORIZATION_KEY =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final ServiceToken serviceToken;
    private final String scope;

    public GrpcJwtClientInterceptor(ServiceToken serviceToken, String scope) {
        this.serviceToken = serviceToken;
        this.scope = scope;
    }

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOptions,
            Channel next) {
        return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, callOptions)) {
            @Override
            public void start(Listener<RespT> responseListener, Metadata headers) {
                headers.put(AUTHORIZATION_KEY, "Bearer " + serviceToken.emitir(scope));
                super.start(responseListener, headers);
            }
        };
    }
}
