package iam.controllers;

import iam.dtos.AuthDtos.*;
import iam.exceptions.AuthException;
import iam.services.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/registro/donante")
    public ResponseEntity<?> registroDonante(@RequestBody RegistroDonanteLocal request) {
        if (request == null || request.tipo() == null || request.datos() == null) {
            return ResponseEntity.badRequest().build();
        }
        String email = authService.registrarDonanteLocal(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("email", email));
    }

    @PostMapping("/registro/entidad")
    public ResponseEntity<?> registroEntidad(@RequestBody RegistroEntidadLocal request) {
        if (request == null || request.datos() == null) {
            return ResponseEntity.badRequest().build();
        }
        String email = authService.registrarEntidadLocal(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("email", email));
    }

    @PostMapping("/social/google")
    public ResponseEntity<AuthResponse> googleLogin(@RequestBody GoogleLoginRequest request) {
        if (request == null || request.token() == null || request.token().isEmpty()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "Token de Google no proporcionado");
        }
        return ResponseEntity.ok(authService.loginConGoogle(request));
    }

    @PostMapping("/social/google/registro-entidad")
    public ResponseEntity<AuthResponse> registroEntidadGoogle(@RequestBody GoogleBeneficiaryRegistrationRequest request) {
        if (request == null || request.token() == null || request.datos() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registrarEntidadConGoogle(request));
    }

    @PostMapping("/social/google/registro-donante")
    public ResponseEntity<AuthResponse> registrarDonanteConGoogle(@RequestBody GoogleDonorRegistrationRequest request) {
        if (request == null || request.token() == null || request.token().isBlank()
                || request.tipo() == null || request.datos() == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "Completá los datos del registro y continuá con Google.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registrarDonanteConGoogle(request));
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<String> handleAuthException(AuthException ex) {
        if (ex.getMessage() == null || ex.getMessage().isBlank()) {
            return ResponseEntity.status(ex.getStatus()).build();
        }
        return ResponseEntity.status(ex.getStatus()).body(ex.getMessage());
    }
}