package com.tp.commons.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos de la documentacion de API (Swagger UI): titulo segun el servicio y
 * esquema Bearer JWT para poder probar los endpoints protegidos con "Authorize".
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(OpenAPI.class)
public class OpenApiConfig {

    @Bean
    public OpenAPI donatrackOpenApi(@Value("${spring.application.name:donatrack}") String servicio) {
        return new OpenAPI()
                .info(new Info()
                        .title("DonaTrack - " + servicio)
                        .version("0.0.1")
                        .description("Documentacion de la API del servicio " + servicio
                                + ". Los endpoints protegidos requieren un JWT: obtenelo en "
                                + "POST /api/auth/login y cargalo con el boton Authorize."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
