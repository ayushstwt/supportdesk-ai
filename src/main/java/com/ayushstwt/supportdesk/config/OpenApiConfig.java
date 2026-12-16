package com.ayushstwt.supportdesk.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI supportDeskOpenApi() {
        return new OpenAPI().info(new Info().title("SupportDesk AI API").version("v1")
                .description("Customer support API. Chat replies come from a model hosted on Groq."));
    }
}
