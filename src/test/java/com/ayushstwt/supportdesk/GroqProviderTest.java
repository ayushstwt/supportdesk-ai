package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Runs the real client against a local stand-in for Groq. */
@Import({TestcontainersConfiguration.class, TestAdminAccess.class})
@SpringBootTest(properties = "spring.ai.openai.max-retries=0")
@AutoConfigureMockMvc
class GroqProviderTest {

    private static final HttpServer GROQ = startServer();

    private static int status;
    private static String body;
    private static String retryAfter;
    private static String requestPath;
    private static String requestBody;

    @Autowired
    private MockMvc mockMvc;
    private String chatUrl;

    @DynamicPropertySource
    static void groqUrl(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url",
                () -> "http://localhost:" + GROQ.getAddress().getPort() + "/openai/v1");
    }

    @AfterAll
    static void stopServer() {
        GROQ.stop(0);
    }

    @BeforeEach
    void createTenant() throws Exception {
        retryAfter = null;
        String tenant = mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Acme\",\"slug\":\"" + UUID.randomUUID() + "\",\"plan\":\"FREE\"}"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(tenant, "$.data.id");
        chatUrl = "/api/v1/tenants/" + id + "/chat";
    }

    @Test
    void sendsTheChatRequestToGroq() throws Exception {
        status = 200;
        body = """
                {"id":"1","object":"chat.completion","created":1,"model":"test-model",
                 "choices":[{"index":0,"finish_reason":"stop","message":{"role":"assistant","content":"Hello!"}}]}""";

        MockHttpServletResponse response = chat();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("Hello!");
        assertThat(requestPath).isEqualTo("/openai/v1/chat/completions");
        assertThat(requestBody).contains("test-model").doesNotContain("temperature");
    }

    @Test
    void reportsRateLimitWithTheProvidersRetryAfter() throws Exception {
        failWith(429);
        retryAfter = "7";

        MockHttpServletResponse response = chat();

        assertProviderError(response, "Please retry shortly");
        assertThat(response.getHeader("Retry-After")).isEqualTo("7");
    }

    @Test
    void omitsRetryAfterWhenTheProviderSendsNone() throws Exception {
        failWith(429);

        MockHttpServletResponse response = chat();

        assertProviderError(response, "Please retry shortly");
        assertThat(response.getHeader("Retry-After")).isNull();
    }

    @Test
    void hidesOtherProviderFailures() throws Exception {
        for (int failure : new int[] {400, 401, 404, 500}) {
            failWith(failure);

            assertProviderError(chat(), "AI provider is unavailable");
        }
    }

    private static void failWith(int failure) {
        status = failure;
        body = "{\"error\":{\"message\":\"secret-provider-detail for org_123\",\"type\":\"x\"}}";
    }

    private MockHttpServletResponse chat() throws Exception {
        return mockMvc.perform(post(chatUrl).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"hi\"}")).andReturn().getResponse();
    }

    private static void assertProviderError(MockHttpServletResponse response, String message) throws Exception {
        assertThat(response.getStatus()).isEqualTo(502);
        assertThat(response.getContentAsString())
                .contains("\"errorCode\":\"E008\"", message)
                .doesNotContain("secret-provider-detail", "org_123", "Exception", "localhost");
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                requestPath = exchange.getRequestURI().getPath();
                requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                if (retryAfter != null) {
                    exchange.getResponseHeaders().add("Retry-After", retryAfter);
                }
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
