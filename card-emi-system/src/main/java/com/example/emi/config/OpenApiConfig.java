package com.example.emi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI at /swagger-ui.html. Use the Authorize button and paste a token from POST /auth/login. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI emiOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Card EMI Management System API").version("1.0")
                        .description("Convert card purchases into EMI plans, pay instalments, foreclose, and run reports."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
