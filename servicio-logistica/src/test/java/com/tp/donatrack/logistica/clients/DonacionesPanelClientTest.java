package com.tp.donatrack.logistica.clients;

import com.sun.net.httpserver.HttpServer;
import com.tp.commons.config.ServiceToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * Si donaciones tarda mas que el timeout de lectura, el panel recibe 503 con un mensaje claro
 * (antes el timeout se escapaba como 500 en "Recorridos actuales").
 */
class DonacionesPanelClientTest {

    private HttpServer servidor;

    @AfterEach
    void apagar() {
        if (servidor != null) servidor.stop(0);
    }

    private String levantar(long demoraMs, String cuerpo) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/interno/logistica/estados", intercambio -> {
            try {
                Thread.sleep(demoraMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    private DonacionesPanelClient cliente(String url, int readTimeoutMs) {
        ServiceToken token = mock(ServiceToken.class);
        when(token.emitir(anyString())).thenReturn("token-de-prueba");
        return new DonacionesPanelClient(url, token, 1000, readTimeoutMs);
    }

    @Test
    void timeoutDeLecturaDevuelve503YNo500() throws IOException {
        var cliente = cliente(levantar(1500, "[]"), 300);

        var error = assertThrows(ResponseStatusException.class, () -> cliente.estados(List.of("panel-x")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertTrue(error.getReason().contains("tardó demasiado"), error.getReason());
    }

    @Test
    void respuestaDentroDelTimeoutSeLeeNormalmente() throws IOException {
        var cliente = cliente(levantar(50,
                "[{\"id\":7,\"entidadId\":3,\"entidad\":\"Comedor\",\"direccion\":\"Calle 1\",\"cantidad\":2,"
                        + "\"unidad\":\"UNIDADES\",\"estado\":\"EN_PLANIFICACION\",\"rutaId\":\"panel-x\",\"llegada\":null}]"),
                2000);

        var segmentos = cliente.estados(List.of("panel-x"));

        assertEquals(1, segmentos.size());
        assertEquals(7L, segmentos.getFirst().id());
        assertEquals("panel-x", segmentos.getFirst().rutaId());
    }
}
