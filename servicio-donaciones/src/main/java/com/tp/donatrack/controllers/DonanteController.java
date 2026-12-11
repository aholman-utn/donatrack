package com.tp.donatrack.controllers;

import com.tp.commons.domain.notificador.TipoNotificador;
import com.tp.commons.dtos.PaginaResponse;
import com.tp.commons.dtos.notificador.NotificacionRequestDTO;
import com.tp.commons.services.notificador.NotificacionQueueClient;
import com.tp.donatrack.domain.persona.Persona;
import com.tp.donatrack.domain.persona.PersonaHumana;
import com.tp.donatrack.domain.persona.PersonaJuridica;
import com.tp.donatrack.domain.persona.TipoPersona;
import com.tp.donatrack.dtos.ImportacionResponseDTO;
import com.tp.donatrack.dtos.CrearPersonaHumanaRequest;
import com.tp.donatrack.dtos.CrearPersonaJuridicaRequest;
import com.tp.donatrack.dtos.*;
import com.tp.donatrack.domain.donante.Donante;
import com.tp.donatrack.routes.DonanteRoutes;
import com.tp.donatrack.services.DonanteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(DonanteRoutes.BASE)
public class DonanteController {

    private final DonanteService donanteService;
    private final NotificacionQueueClient notificacionQueueClient;

    public DonanteController(
            DonanteService donanteService,
            NotificacionQueueClient notificacionQueueClient
    ) {
        this.donanteService = donanteService;
        this.notificacionQueueClient = notificacionQueueClient;
    }

    // GET /donantes → listar todos
    @GetMapping
    public ResponseEntity<PaginaResponse<Donante>> listarTodos(
            @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "50") int tamanio) {
        return ResponseEntity.ok(donanteService.listarTodos(pagina, tamanio));
    }

    // GET /donantes/{id} → busca un donante por id
    @GetMapping(DonanteRoutes.POR_ID)
    public ResponseEntity<Donante> buscarDonante(@PathVariable Long id) {
        Donante donante = donanteService.buscarDonantePorId(id);
        if (donante == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(donante);
    }

    @GetMapping({"/buscar", "/buscar/email"})
    public ResponseEntity<PaginaResponse<Donante>> buscarPorCorreo(
            @RequestParam String email,
            @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "50") int tamanio) {
        String correo = email.strip();
        if (!correo.matches("\\S{2,254}")) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(donanteService.buscarPorCorreo(correo, pagina, tamanio));
    }

    @GetMapping("/buscar/nombre")
    public ResponseEntity<PaginaResponse<Donante>> buscarPorNombre(
            @RequestParam String nombre,
            @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "50") int tamanio) {
        String fragmento = nombre.strip();
        if (!fragmento.matches(".{2,254}")) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(donanteService.buscarPorNombre(fragmento, pagina, tamanio));
    }

    @GetMapping("/dni")
    public ResponseEntity<List<DonanteEncontrado>> buscarPorDni(@RequestParam String dni) {
        String numero = dni.replaceAll("[.\\s-]", "");
        if (!numero.matches("[0-9]{3,8}")) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(donanteService.buscarPorDni(numero).stream()
                .map(DonanteEncontrado::desde).toList());
    }

    public record DonanteEncontrado(Long id, String nombre, String email, String dni, TipoPersona tipoDonante) {
        static DonanteEncontrado desde(Donante donante) {
            Persona persona = donante.getPersona();
            String email = persona.getMediosDeContacto().stream()
                    .filter(contacto -> contacto.getTipoNotificador() == TipoNotificador.EMAIL)
                    .filter(contacto -> contacto.getValor() != null && !contacto.getValor().isBlank())
                    .sorted(Comparator.comparing(contacto -> !contacto.isEsPredeterminado()))
                    .map(contacto -> contacto.getValor())
                    .findFirst()
                    .orElse(null);
            String dni = persona instanceof PersonaHumana humana ? humana.getNroDocumento() : null;
            TipoPersona tipoDonante = persona instanceof PersonaHumana ? TipoPersona.HUMANA
                    : persona instanceof PersonaJuridica ? TipoPersona.JURIDICA : null;
            return new DonanteEncontrado(donante.getId(), donante.getNombreCompleto(), email, dni, tipoDonante);
        }
    }

    // POST http://localhost:8080/donantes/humano → crear donante humano
    /*
     * En el BODY -> raw
     * {
     * "nombre": "pepe",
     * "apellido": "pangaro",
     * "nroDocumento": 12345678,
     * "mediosDeContacto": [
     * { "medio": "EMAIL", "valor": "pepe@mail.com" }
     * ],
     * "medioPredeterminado": {
     * "medio": "EMAIL",
     * "valor": "pepe@mail.com"
     * }
     * }
     */
    @PostMapping(DonanteRoutes.HUMANO)
    public ResponseEntity<Donante> crearHumano(
            @Valid @RequestBody CrearPersonaHumanaRequest request) {
        Donante donante = donanteService.registrar(request.toDomain());
        Persona persona = donante.getPersona();
        boolean enviada = notificacionQueueClient.notificar(
                persona.getTipoNotificadorPreferido(),
                persona.getContactoPredeterminado(),
                "Gracias por registrarte como donante.",
                "¡Bienvenido a Donatrack!",
                persona.getId()
        );
        if (!enviada) {
            System.err.println("La notificación de bienvenida no pudo enviarse.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(donante);
    }

    // POST /donantes/juridico → crear donante jurídico
    @PostMapping(DonanteRoutes.JURIDICO)
    public ResponseEntity<Donante> crearJuridico(
            @Valid @RequestBody CrearPersonaJuridicaRequest request) {

        Donante donante = donanteService.registrar(request.toDomain());
        Persona persona = donante.getPersona();
        System.err.println("Persona: "+persona.getId());
        boolean enviada = notificacionQueueClient.notificar(
                persona.getTipoNotificadorPreferido(),
                persona.getContactoPredeterminado(),
                "Gracias por registrarte como donante.",
                "¡Bienvenido a Donatrack!",
                persona.getId()
        );
        if (!enviada) {
            System.err.println("La notificación de bienvenida no pudo enviarse.");
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(donante);
    }

    // POST /donantes/importar → importa un csv
    @PostMapping("/importar")
    public ResponseEntity<ImportacionResponseDTO> importarCSV(@RequestParam("file") MultipartFile csv) {

        ImportacionResponseDTO response = donanteService.importarDonantes(csv);

        return ResponseEntity.ok(response);
    }

    // PUT /donantes/{id}/humano → actualizar donante humano
    @PutMapping(DonanteRoutes.ACTUALIZAR_HUMANO)
    public ResponseEntity<Donante> actualizarHumano(
            @PathVariable Long id,
            @Valid @RequestBody CrearPersonaHumanaRequest request) {

        Donante actualizado = donanteService.actualizar(id, request.toDomain());
        return ResponseEntity.ok(actualizado);
    }

    // PUT /donantes/{id}/juridico → actualizar donante jurídico
    @PutMapping(DonanteRoutes.ACTUALIZAR_JURIDICO)
    public ResponseEntity<Donante> actualizarJuridico(
            @PathVariable Long id,
            @Valid @RequestBody CrearPersonaJuridicaRequest request) {

        Donante actualizado = donanteService.actualizar(id, request.toDomain());
        return ResponseEntity.ok(actualizado);
    }

    // DELETE /donantes/{id} → elimina el donante con ese id
    @DeleteMapping(DonanteRoutes.POR_ID)
    public ResponseEntity<Donante> eliminar(@PathVariable Long id) {
        donanteService.eliminarPorId(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/simular-inactividad")
    public void simularInactividad(@PathVariable Long id) {
        Donante donante = donanteService.buscarDonantePorId(id);
        
        if (donante != null) {
            donante.getPersona().setFechaUltimaInteraccion(LocalDateTime.now().minusDays(32));
            System.out.println("Fecha seteada para: " + donante.getPersona().getId());
        } else {
            throw new RuntimeException("Donante no encontrado");
        }
    }

    // GET /donantes/perfil/{donanteId}
    @GetMapping("/perfil/{donanteId}")
    public ResponseEntity<com.tp.donatrack.dtos.PerfilDonanteDTO> obtenerPerfil(@PathVariable Long donanteId) {
        return ResponseEntity.ok(donanteService.obtenerPerfilDonante(donanteId));
    }

    // GET /donantes/metricas/{donanteId}
    @GetMapping("/metricas/{donanteId}")
    public ResponseEntity<com.tp.donatrack.dtos.MetricasActividadDTO> obtenerMetricas(@PathVariable Long donanteId) {
        return ResponseEntity.ok(donanteService.obtenerMetricas(donanteId));
    }

    @GetMapping("/{id}/contacto-notificacion")
    public ResponseEntity<NotificacionRequestDTO> obtenerContactoParaNotificacion(@PathVariable Long id) {
        Donante donante = donanteService.buscarDonantePorId(id);

        if (donante == null || donante.getPersona() == null || donante.getPersona().getMedioPredeterminado() == null) {
            return ResponseEntity.notFound().build();
        }

        Map<String, String> mapaMedio = donante.getPersona().getMedioPredeterminado();
        String tipoString = mapaMedio.get("medio");
        String valor = mapaMedio.get("valor");

        if (tipoString == null || valor == null) {
            return ResponseEntity.badRequest().build();
        }

        NotificacionRequestDTO responseDTO = new NotificacionRequestDTO();

        responseDTO.setMedio(TipoNotificador.valueOf(tipoString.toUpperCase()));
        responseDTO.setDestinatario(valor);
        responseDTO.setIdPersona(donante.getPersona().getId());

        responseDTO.setMensaje(null);
        responseDTO.setAsunto(null);

        return ResponseEntity.ok(responseDTO);
    }

    // GET /donantes/ids-mision-actual → lista de donantes con su misión actual y nivel
    @GetMapping("/ids-mision-actual")
    public ResponseEntity<List<com.tp.commons.dtos.incentivos.DonanteRachaDTO>> obtenerDonantesConMisionActual() {
        return ResponseEntity.ok(donanteService.obtenerDonantesConMisionActual());
    }

    // GET /donantes/{id}/fecha-ultima-donacion → fecha de la última donación del donante
    @GetMapping("/{id}/fecha-ultima-donacion")
    public ResponseEntity<Map<String, String>> obtenerFechaUltimaDonacion(@PathVariable Long id) {
        java.time.LocalDate fecha = donanteService.obtenerFechaUltimaDonacion(id);
        Map<String, String> response = new java.util.HashMap<>();
        response.put("fechaUltimaDonacion", fecha != null ? fecha.toString() : null);
        return ResponseEntity.ok(response);
    }

    // PUT /donantes/{id}/resetear-progreso-racha → resetea el progreso del donante a 0
    @PutMapping("/{id}/resetear-progreso-racha")
    public ResponseEntity<Void> resetearProgresoRacha(@PathVariable Long id) {
        donanteService.resetearProgresoRacha(id);
        return ResponseEntity.ok().build();
    }
}
