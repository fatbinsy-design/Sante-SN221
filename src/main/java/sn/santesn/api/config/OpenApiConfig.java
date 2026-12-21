package sn.santesn.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentation Swagger disponible sur /api-docs (JSON sur /api-docs.json). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI santeSnOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Santé SN")
                        .version("1.0.0")
                        .description("API REST de la plateforme de télémédecine Santé SN - Spring Boot / Spring Security / JPA"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
