package com.fullcycle.admin.catalogo.infrastructure.configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// TODO(security): Enforce rate limiting at the API Gateway / reverse proxy layer in production.
@OpenAPIDefinition(
        info = @Info(
                title = "Admin do Catálogo GatoFlix",
                description = "Microsserviço de administração do catálogo de vídeos da plataforma GatoFlix",
                version = "1.0.0"
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
@AutoConfigurationPackage(basePackages = "com.fullcycle.admin.catalogo")
@SpringBootApplication(scanBasePackages = "com.fullcycle.admin.catalogo")
public class WebServerConfig {
}
