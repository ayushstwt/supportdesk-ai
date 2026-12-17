package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class AdminKeyStartupTest {

    @Container
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @ParameterizedTest
    @ValueSource(strings = {"", "only-31-characters-long-key-012"})
    void refusesToStartWithoutAUsableAdminKey(String adminKey, CapturedOutput output) {
        assertThatThrownBy(() -> start(adminKey).close())
                .rootCause()
                .hasMessage("SUPPORTDESK_ADMIN_API_KEY must be set and have at least 32 characters");
        assertThat(output).contains("APPLICATION FAILED TO START", "SUPPORTDESK_ADMIN_API_KEY must be set",
                        "Set SUPPORTDESK_ADMIN_API_KEY to a long random value")
                .doesNotContain("\tat org.springframework", "only-31-characters");
    }

    @Test
    void startsWithAKeyOfTheMinimumLength() {
        start("k".repeat(32)).close();
    }

    private static ConfigurableApplicationContext start(String adminKey) {
        return SpringApplication.run(SupportdeskAiApplication.class,
                "--server.port=0",
                "--spring.docker.compose.enabled=false",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword(),
                "--supportdesk.security.admin-api-key=" + adminKey);
    }
}
