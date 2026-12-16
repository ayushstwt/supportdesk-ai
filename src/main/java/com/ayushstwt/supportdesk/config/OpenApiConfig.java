package com.ayushstwt.supportdesk.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String TENANT_KEY = "tenantKey";
    private static final String ADMIN_KEY = "adminKey";

    @Bean
    OpenAPI supportDeskOpenApi() {
        return new OpenAPI().info(new Info().title("SupportDesk AI API").version("v1")
                        .description("Customer support API. Chat replies come from a model hosted on Groq."))
                .components(new Components()
                        .addSecuritySchemes(TENANT_KEY, header("X-API-Key", "Key of one tenant"))
                        .addSecuritySchemes(ADMIN_KEY, header("X-Admin-Key", "Key of the operator")))
                // Two entries: either one is enough
                .addSecurityItem(new SecurityRequirement().addList(TENANT_KEY))
                .addSecurityItem(new SecurityRequirement().addList(ADMIN_KEY));
    }

    /** Every operation can be refused, so the two responses are added in one place. */
    @Bean
    OpenApiCustomizer securityResponses() {
        return openApi -> openApi.getPaths().values().forEach(path -> path.readOperations().forEach(operation -> {
            operation.getResponses().addApiResponse("401",
                    error("Missing or invalid key", OpenApiExamples.UNAUTHORIZED));
            operation.getResponses().addApiResponse("403",
                    error("The key does not allow this", OpenApiExamples.FORBIDDEN));
        }));
    }

    private static SecurityScheme header(String name, String description) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER)
                .name(name).description(description);
    }

    private static ApiResponse error(String description, String example) {
        return new ApiResponse().description(description).content(new Content().addMediaType("application/json",
                new MediaType().addExamples("error", new Example().value(example))));
    }
}
