package com.tp.commons.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.http.HttpMethod;
import static org.springframework.security.authorization.AuthorizationManagers.allOf;
import static org.springframework.security.authorization.AuthorizationManagers.not;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import static org.springframework.security.authorization.AuthorityAuthorizationManager.hasAnyAuthority;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CommonsSecurityConfig {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // Documentacion de la API (Swagger UI y OpenAPI): publica en cada servicio.
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/publico/**",
                                "/incentivos/publico/ranking-mensual-top3",
                                "/api/comprobantes/{id}",
                                "/img/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/donantes/identidad").hasAuthority("SCOPE_DONANTE_LOOKUP")
                        .requestMatchers(HttpMethod.GET, "/entidadBeneficiaria/identidad").hasAuthority("SCOPE_ENTIDAD_REGISTRATION")
                        .requestMatchers(HttpMethod.POST, "/entidadBeneficiaria/registro-publico").hasAuthority("SCOPE_ENTIDAD_REGISTRATION")
                        .requestMatchers(HttpMethod.GET, "/api/necesidades/me", "/api/necesidades/me/**").hasAuthority("SCOPE_ENTIDAD_BENEFICIARIA")
                        .requestMatchers(HttpMethod.POST, "/api/necesidades/me").hasAuthority("SCOPE_ENTIDAD_BENEFICIARIA")
                        .requestMatchers(HttpMethod.GET, "/entidades/me/**").hasAuthority("SCOPE_ENTIDAD_BENEFICIARIA")
                        .requestMatchers(HttpMethod.POST, "/entidades/me/donaciones/*/segmentos/*/recepcion",
                                "/entidades/me/donaciones/*/segmentos/*/no-recibida").hasAuthority("SCOPE_ENTIDAD_BENEFICIARIA")
                        .requestMatchers("/entidades/me/**").denyAll()
                        .requestMatchers(HttpMethod.GET, "/api/notificaciones/personas/*")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR", "SCOPE_DONACIONES_NOTIFICACIONES")
                        .requestMatchers(HttpMethod.POST, "/api/necesidades")
                                .hasAnyAuthority("SCOPE_ENTIDAD_BENEFICIARIA", "SCOPE_ADMIN", "SCOPE_SUPERVISOR")
                        .requestMatchers(HttpMethod.POST, "/donantes/registro-publico").hasAuthority("SCOPE_DONANTE_REGISTRATION")
                        .requestMatchers(HttpMethod.GET, "/donantes/me/**", "/incentivos/misiones",
                                "/api/notificaciones/me").hasAuthority("SCOPE_DONANTE")
                        .requestMatchers(HttpMethod.PUT, "/donantes/me/insignias").hasAuthority("SCOPE_DONANTE")
                        .requestMatchers("/donantes/me/**").denyAll()
                        .requestMatchers(HttpMethod.POST, "/donantes/humano", "/donantes/juridico",
                                "/donantes/importar").hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR")
                        .requestMatchers("/api/users/supervisores", "/api/users/administradores-logistica").hasAuthority("SCOPE_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/logistica/**", "/api/logistica/*").hasAuthority("SCOPE_ADMIN_LOGISTICA")
                        .requestMatchers(HttpMethod.POST, "/api/logistica/**", "/api/logistica/*").hasAuthority("SCOPE_ADMIN_LOGISTICA")
                        .requestMatchers("/interno/logistica/**").hasAuthority("SCOPE_LOGISTICA_DONACIONES")
                        .requestMatchers(HttpMethod.POST, "/incentivos/entrega")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR", "SCOPE_DONACIONES_INCENTIVOS")
                        .requestMatchers(HttpMethod.GET, "/donantes/buscar", "/donantes/dni")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR")
                        .requestMatchers(HttpMethod.POST, "/donaciones")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR")
                        .requestMatchers(HttpMethod.GET, "/donantes", "/donantes/*/contacto-notificacion",
                                "/donantes/ids-mision-actual", "/donantes/*/fecha-ultima-donacion",
                                "/donaciones-segmentadas/indicadores/**",
                                "/donaciones-segmentadas")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_ADMIN_LOGISTICA","SCOPE_SUPERVISOR", "SCOPE_INCENTIVOS_DONACIONES")
                        .requestMatchers(HttpMethod.PUT, "/donantes/*/resetear-progreso-racha")
                                .hasAnyAuthority("SCOPE_ADMIN", "SCOPE_SUPERVISOR", "SCOPE_INCENTIVOS_DONACIONES")
                        .anyRequest().access(allOf(AuthenticatedAuthorizationManager.authenticated(),
                                not(hasAnyAuthority("SCOPE_DONANTE", "SCOPE_DONANTE_LOOKUP",
                                        "SCOPE_DONANTE_REGISTRATION", "SCOPE_ENTIDAD_REGISTRATION", "SCOPE_ENTIDAD_BENEFICIARIA",
                                        "SCOPE_DONACIONES_INCENTIVOS", "SCOPE_INCENTIVOS_DONACIONES",
                                        "SCOPE_DONACIONES_NOTIFICACIONES", "SCOPE_ADMIN_LOGISTICA", "SCOPE_LOGISTICA_DONACIONES"))))
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(jwtDecoder())));

        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        SecretKeySpec secretKey = new SecretKeySpec(
                jwtSecret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );
        return NimbusJwtDecoder.withSecretKey(secretKey).build();
    }
}
