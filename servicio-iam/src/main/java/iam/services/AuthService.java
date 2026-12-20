package iam.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import iam.clients.DonacionesClient;
import iam.domain.User;
import iam.dtos.AuthDtos.*;
import iam.enums.AuthProvider;
import iam.enums.Role;
import iam.exceptions.AuthException;
import iam.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DonacionesClient donacionesClient;
    private final GoogleIdTokenVerifier googleVerifier;

    public AuthService(
            JwtService jwtService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            DonacionesClient donacionesClient,
            @Value("${google.client.id}") String googleClientId
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.donacionesClient = donacionesClient;
        this.googleVerifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), new GsonFactory())
                .setAudience(Collections.singletonList(googleClientId))
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email() == null ? "" : request.email().trim();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();

            if (user.getProvider() == AuthProvider.GOOGLE) {
                throw new AuthException(HttpStatus.UNAUTHORIZED, "Esta cuenta utiliza Google para ingresar.");
            }

            if (request.password() != null
                    && user.getPassword() != null
                    && passwordEncoder.matches(request.password(), user.getPassword())
                    && (user.getRole() != Role.DONANTE || user.getDonanteId() != null)
                    && (user.getRole() != Role.ENTIDAD_BENEFICIARIA || user.getEntidadBeneficiariaId() != null)) {
                return construirAuthResponse(user, user.getDonanteId(), user.getEntidadBeneficiariaId());
            }
        }

        throw new AuthException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas");
    }

    public String registrarDonanteLocal(RegistroDonanteLocal request) {
        String email = extraerCorreoValido(request.datos());
        validarPassword(request.password());

        User user = obtenerUsuarioPendienteOValidarConflicto(email, request.password(), Role.DONANTE);

        if (user == null) {
            if (donacionesClient.buscarIdentidadDonante(email).isPresent()) {
                throw new AuthException(HttpStatus.CONFLICT, "Ya existe un perfil con ese correo.");
            }
            user = guardarUsuarioPendiente(email, request.password(), Role.DONANTE);
        }

        try {
            Long perfilId = donacionesClient.buscarIdentidadDonante(email)
                    .orElseGet(() -> donacionesClient.registrarDonantePublico(email, request.tipo(), request.datos()));

            if (perfilId == null) {
                throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo completar el registro.");
            }

            user.setDonanteId(perfilId);
            userRepository.save(user);
            return email;
        } catch (AuthException e) {
            throw e;
        } catch (HttpClientErrorException error) {
            throw new AuthException(HttpStatus.valueOf(error.getStatusCode().value()), error.getResponseBodyAsString());
        } catch (Exception error) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo completar el registro. Intentá nuevamente.");
        }
    }

    public String registrarEntidadLocal(RegistroEntidadLocal request) {
        String email = extraerCorreoValido(request.datos());
        validarPassword(request.password());

        User user = obtenerUsuarioPendienteOValidarConflicto(email, request.password(), Role.ENTIDAD_BENEFICIARIA);
        String etapa = "consultar identidad en Donaciones";

        try {
            Long entidadId = donacionesClient.buscarIdentidadEntidad(email).orElse(null);

            if (user == null && entidadId != null) {
                throw new AuthException(HttpStatus.CONFLICT, "Ya existe una entidad con ese correo.");
            }

            if (user == null) {
                etapa = "guardar cuenta pendiente en IAM";
                user = guardarUsuarioPendiente(email, request.password(), Role.ENTIDAD_BENEFICIARIA);
            }

            if (entidadId == null) {
                etapa = "crear entidad en Donaciones";
                entidadId = donacionesClient.registrarEntidadPublica(email, request.datos());
            }

            if (entidadId == null) {
                throw new IllegalStateException("Donaciones no devolvió el ID de la entidad");
            }

            etapa = "vincular entidad en IAM";
            user.setEntidadBeneficiariaId(entidadId);
            userRepository.saveAndFlush(user);
            return email;
        } catch (AuthException e) {
            throw e;
        } catch (HttpClientErrorException error) {
            logger.warn("Alta de entidad: etapa '{}', Donaciones respondió {}", etapa, error.getStatusCode().value());
            String motivo = error.getResponseBodyAsString();
            if (motivo.isBlank() && error.getStatusCode().value() == 409) {
                motivo = "Ya existe una entidad con ese correo o CUIT. Pedí a administración que revise el acceso.";
            }
            throw new AuthException(HttpStatus.valueOf(error.getStatusCode().value()), motivo);
        } catch (RuntimeException error) {
            logger.warn("Alta de entidad: falló la etapa '{}' ({})", etapa, error.getClass().getSimpleName());
            throw new AuthException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo completar el registro. Reintentá con el mismo correo y contraseña."
            );
        }
    }

    public AuthResponse loginConGoogle(GoogleLoginRequest request) {
        GoogleIdToken.Payload payload = verificarTokenGoogle(request.token(), HttpStatus.INTERNAL_SERVER_ERROR,
                "No se pudo completar el ingreso con Google.");
        String email = payload.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && user.getProvider() == AuthProvider.LOCAL
                && (user.getRole() == Role.DONANTE || user.getRole() == Role.ENTIDAD_BENEFICIARIA)) {
            throw new AuthException(HttpStatus.FORBIDDEN, "Ingresá con correo y contraseña.");
        }

        Long donanteId = null;
        if (user == null || user.getRole() == Role.DONANTE) {
            donanteId = donacionesClient.buscarIdentidadDonante(email)
                    .orElseThrow(() -> new AuthException(HttpStatus.FORBIDDEN, "Tu correo todavía no está registrado en DonaTrack."));
        }

        if (user == null) {
            user = User.builder().email(email).role(Role.DONANTE).provider(AuthProvider.GOOGLE).build();
        }

        if (user.getId() == null || user.getName() == null || user.getPicture() == null) {
            if (user.getName() == null) user.setName((String) payload.get("name"));
            if (user.getPicture() == null) user.setPicture((String) payload.get("picture"));
            user = userRepository.save(user);
        }

        return construirAuthResponse(user, donanteId, user.getEntidadBeneficiariaId());
    }

    public AuthResponse registrarEntidadConGoogle(GoogleBeneficiaryRegistrationRequest request) {
        GoogleIdToken.Payload payload = verificarTokenGoogle(request.token(), HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo completar el registro.");
        String email = payload.getEmail().trim().toLowerCase(Locale.ROOT);

        if (!email.equals(extraerCorreo(request.datos()))) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "El correo institucional debe coincidir con Google.");
        }
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new AuthException(HttpStatus.CONFLICT, "El correo ya tiene una cuenta.");
        }

        try {
            Long entidadId = donacionesClient.registrarEntidadPublica(email, request.datos());
            if (entidadId == null) {
                throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo completar el registro.");
            }

            User user = userRepository.save(User.builder()
                    .email(email)
                    .role(Role.ENTIDAD_BENEFICIARIA)
                    .provider(AuthProvider.GOOGLE)
                    .entidadBeneficiariaId(entidadId)
                    .build());

            return construirAuthResponse(user, null, entidadId);
        } catch (AuthException e) {
            throw e;
        } catch (HttpClientErrorException error) {
            throw new AuthException(HttpStatus.valueOf(error.getStatusCode().value()), error.getResponseBodyAsString());
        } catch (Exception error) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo completar el registro.");
        }
    }

    public AuthResponse registrarDonanteConGoogle(GoogleDonorRegistrationRequest request) {
        GoogleIdToken.Payload payload = verificarTokenGoogle(request.token(), HttpStatus.INTERNAL_SERVER_ERROR,
                "No se pudo completar el registro con Google.");
        String email = payload.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && user.getRole() != Role.DONANTE) {
            throw new AuthException(HttpStatus.CONFLICT, "Este correo ya pertenece a otra cuenta de DonaTrack. Iniciá sesión.");
        }

        try {
            Long donanteId = donacionesClient.registrarDonantePublico(email, request.tipo(), request.datos());
            if (donanteId == null) {
                throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo confirmar el registro del donante.");
            }

            if (user == null) {
                user = User.builder().email(email).role(Role.DONANTE).provider(AuthProvider.GOOGLE).build();
            }
            if (user.getName() == null) user.setName((String) payload.get("name"));
            if (user.getPicture() == null) user.setPicture((String) payload.get("picture"));
            user = userRepository.save(user);

            return construirAuthResponse(user, donanteId, user.getEntidadBeneficiariaId());
        } catch (AuthException e) {
            throw e;
        } catch (HttpClientErrorException error) {
            throw new AuthException(HttpStatus.valueOf(error.getStatusCode().value()), error.getResponseBodyAsString());
        } catch (Exception e) {
            throw new AuthException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo completar el registro con Google.");
        }
    }

    // --- Métodos auxiliares privados ---

    private GoogleIdToken.Payload verificarTokenGoogle(String idTokenString, HttpStatus errorStatus, String errorFallback) {
        GoogleIdToken idToken;
        try {
            idToken = googleVerifier.verify(idTokenString);
        } catch (Exception e) {
            throw new AuthException(errorStatus, errorFallback);
        }
        if (idToken == null || !Boolean.TRUE.equals(idToken.getPayload().getEmailVerified())) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "Google no pudo verificar el correo.");
        }
        return idToken.getPayload();
    }

    private void validarPassword(String password) {
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "La contraseña debe tener al menos 8 caracteres y hasta 72 bytes.");
        }
    }

    private User obtenerUsuarioPendienteOValidarConflicto(String email, String password, Role role) {
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && (user.getRole() != role
                || user.getProvider() != AuthProvider.LOCAL
                || !passwordEncoder.matches(password, user.getPassword()))) {
            throw new AuthException(HttpStatus.CONFLICT, "El correo ya tiene una cuenta.");
        }
        if (user != null && (user.getDonanteId() != null || user.getEntidadBeneficiariaId() != null)) {
            throw new AuthException(HttpStatus.CONFLICT, "El correo ya tiene una cuenta.");
        }
        return user;
    }

    private User guardarUsuarioPendiente(String email, String password, Role role) {
        try {
            return userRepository.saveAndFlush(User.builder()
                    .email(email)
                    .password(passwordEncoder.encode(password))
                    .role(role)
                    .provider(AuthProvider.LOCAL)
                    .build());
        } catch (DataIntegrityViolationException duplicate) {
            throw new AuthException(HttpStatus.CONFLICT, "El correo ya tiene una cuenta.");
        }
    }

    private String extraerCorreoValido(JsonNode datos) {
        String email = extraerCorreo(datos);
        if (email == null) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "Ingresá un correo válido.");
        }
        return email;
    }

    private String extraerCorreo(JsonNode datos) {
        JsonNode contactos = datos.path("mediosDeContacto");
        if (!contactos.isArray()) return null;
        for (JsonNode contacto : contactos) {
            if ("EMAIL".equals(contacto.path("medio").asText())) {
                String email = contacto.path("valor").asText().trim().toLowerCase(Locale.ROOT);
                if (email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) return email;
            }
        }
        return null;
    }

    private AuthResponse construirAuthResponse(User user, Long donanteId, Long entidadId) {
        String token = jwtService.generarToken(user.getEmail(), user.getRole(), donanteId, entidadId);
        UserDTO userDTO = new UserDTO(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                user.getName(),
                user.getPicture()
        );
        return new AuthResponse(token, userDTO);
    }
}