package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayushstwt.supportdesk.dto.TenantCreateRequest;
import com.ayushstwt.supportdesk.service.ChatSessionService;
import com.ayushstwt.supportdesk.service.SessionChatService;
import com.ayushstwt.supportdesk.service.TenantService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

class SessionRestartTest {

    @Test
    void conversationSurvivesAnApplicationRestart() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
             FakeGroq groq = new FakeGroq()) {
            postgres.start();
            long tenantId;
            UUID sessionId;
            try (ConfigurableApplicationContext first = start(postgres, groq)) {
                tenantId = first.getBean(TenantService.class)
                        .create(new TenantCreateRequest("Acme", "restart", "FREE")).id();
                sessionId = first.getBean(ChatSessionService.class).create(tenantId, "customer-1").sessionId();
                first.getBean(SessionChatService.class).send(tenantId, sessionId, "my order is 1234");
            }

            try (ConfigurableApplicationContext second = start(postgres, groq)) {
                second.getBean(SessionChatService.class).send(tenantId, sessionId, "what was my order?");
            }

            assertThat(groq.lastRequest()).contains("my order is 1234", "what was my order?");
        }
    }

    private static ConfigurableApplicationContext start(PostgreSQLContainer postgres, FakeGroq groq) {
        return SpringApplication.run(SupportdeskAiApplication.class,
                "--server.port=0",
                "--spring.docker.compose.enabled=false",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword(),
                "--spring.ai.openai.base-url=" + groq.baseUrl());
    }
}
