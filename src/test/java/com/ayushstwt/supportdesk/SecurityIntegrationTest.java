package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.security.ApiKeys;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** No default credentials here: every request states its own. */
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = "spring.ai.openai.max-retries=0")
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static final FakeGroq GROQ = new FakeGroq();
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String T = "/api/v1/tenants/{tenantId}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;
    @Value("${supportdesk.security.admin-api-key}")
    private String adminKey;

    private Tenant first;
    private Tenant second;

    private record Tenant(long id, long keyId, String key, String url) {
    }

    @DynamicPropertySource
    static void groq(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url", GROQ::baseUrl);
    }

    @AfterAll
    static void stopGroq() {
        GROQ.close();
    }

    @BeforeEach
    void createTenants() throws Exception {
        GROQ.reset();
        first = newTenant();
        second = newTenant();
    }

    static Stream<String> endpoints() {
        return Stream.of(
                "POST /api/v1/tenants", "GET /api/v1/tenants", "GET " + T,
                "POST " + T + "/api-keys", "GET " + T + "/api-keys", "DELETE " + T + "/api-keys/{keyId}",
                "POST " + T + "/chat",
                "POST " + T + "/knowledge", "GET " + T + "/knowledge", "GET " + T + "/knowledge/preview",
                "GET " + T + "/knowledge/{entryId}", "PUT " + T + "/knowledge/{entryId}",
                "DELETE " + T + "/knowledge/{entryId}",
                "PUT " + T + "/prompt-config", "GET " + T + "/prompt-config",
                "POST " + T + "/sessions", "GET " + T + "/sessions", "GET " + T + "/sessions/{sessionId}",
                "POST " + T + "/sessions/{sessionId}/messages", "GET " + T + "/sessions/{sessionId}/messages",
                "POST " + T + "/sessions/{sessionId}/messages/stream",
                "POST " + T + "/sessions/{sessionId}/close",
                "GET " + T + "/usage/today",
                "GET " + T + "/analytics/summary", "GET " + T + "/analytics/daily");
    }

    // Fails when an endpoint is added without being listed above
    @Test
    void listsEveryEndpoint() {
        Set<String> mapped = mappings.getHandlerMethods().entrySet().stream()
                .filter(entry -> entry.getValue().getBeanType().getName().startsWith("com.ayushstwt"))
                .flatMap(entry -> entry.getKey().getMethodsCondition().getMethods().stream()
                        .flatMap(method -> entry.getKey().getPatternValues().stream()
                                .map(path -> method.name() + " " + path)))
                .collect(Collectors.toSet());

        assertThat(mapped).containsExactlyInAnyOrderElementsOf(endpoints().toList());
    }

    @ParameterizedTest
    @MethodSource("endpoints")
    void deniesEveryEndpointWithoutAKey(String endpoint) throws Exception {
        String path = url(endpoint);

        mockMvc.perform(call(endpoint))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value("E013"))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @ParameterizedTest
    @MethodSource("endpoints")
    void deniesEveryEndpointToAnotherTenantsKey(String endpoint) throws Exception {
        mockMvc.perform(call(endpoint).header("X-API-Key", second.key()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("E014"))
                .andExpect(jsonPath("$.message").value("Not allowed to access this tenant"))
                .andExpect(jsonPath("$.path").value(url(endpoint)));
    }

    @Test
    void answersEveryBadKeyWithTheSameBody() throws Exception {
        Tenant revoked = newTenant();
        jdbc.update("update tenant_api_key set revoked_at = now() where id = ?", revoked.keyId());
        Tenant expired = newTenant();
        jdbc.update("update tenant_api_key set expires_at = now() - interval '1 second' where id = ?",
                expired.keyId());
        // A real prefix with a wrong secret
        String wrong = first.key().substring(0, 12) + "A".repeat(43);

        List<ResultActions> results = List.of(
                mockMvc.perform(get(first.url())),
                asTenant(get(first.url()), ""),
                asTenant(get(first.url()), "nonsense"),
                asTenant(get(first.url()), wrong),
                asTenant(get(first.url()), ApiKeys.generate().key()),
                asTenant(get(revoked.url()), revoked.key()),
                asTenant(get(expired.url()), expired.key()),
                mockMvc.perform(get(first.url()).header("X-Admin-Key", "not-the-admin-key")),
                // A bad admin header is not rescued by a good tenant key
                mockMvc.perform(get(first.url()).header("X-Admin-Key", "x").header("X-API-Key", first.key())));

        Set<String> bodies = new java.util.HashSet<>();
        for (ResultActions result : results) {
            String body = result.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
            Map<String, Object> fields = JsonPath.read(body, "$");
            fields.remove("timestamp");
            fields.remove("path");
            bodies.add(fields.toString());
        }
        assertThat(bodies).hasSize(1).first().asString().contains("E013");
    }

    @Test
    void letsATenantKeyUseOnlyItsOwnTenant() throws Exception {
        asTenant(get(first.url()), first.key()).andExpect(status().isOk());
        asTenant(get(second.url()), first.key()).andExpect(jsonPath("$.errorCode").value("E014"));
        // The same answer for a tenant that does not exist
        asTenant(get("/api/v1/tenants/999999"), first.key()).andExpect(jsonPath("$.errorCode").value("E014"));
        asTenant(get("/api/v1/tenants/abc"), first.key()).andExpect(jsonPath("$.errorCode").value("E014"));
        asTenant(get("/api/v1/tenants"), first.key()).andExpect(jsonPath("$.errorCode").value("E014"));
    }

    @Test
    void letsTheAdminReachEveryTenantButNothingUnlisted() throws Exception {
        asAdmin(get("/api/v1/tenants")).andExpect(status().isOk());
        asAdmin(get(first.url())).andExpect(status().isOk());
        asAdmin(get(second.url() + "/knowledge")).andExpect(status().isOk());
        asAdmin(get("/api/v1/tenants/999999")).andExpect(jsonPath("$.errorCode").value("E001"));
        asAdmin(get("/api/v1/other")).andExpect(status().isForbidden());
        asAdmin(get("/actuator/env")).andExpect(status().isForbidden());
    }

    @Test
    void showsAKeyOnlyWhenItIsCreated(CapturedOutput output) throws Exception {
        String created = asAdmin(json(post(first.url() + "/api-keys"), "{\"label\":\"second\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn().getResponse().getContentAsString();
        String key = JsonPath.read(created, "$.data.key");

        String listed = asAdmin(get(first.url() + "/api-keys"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata.totalItems").value(2))
                .andExpect(jsonPath("$.data[1].label").value("second"))
                .andExpect(jsonPath("$.data[1].prefix").value(key.substring(3, 11)))
                .andExpect(jsonPath("$.data[1].revoked").value(false))
                .andReturn().getResponse().getContentAsString();

        String tenant = asTenant(get(first.url()), key).andReturn().getResponse().getContentAsString();
        assertThat(listed + tenant).doesNotContain(key, first.key(), ApiKeys.hash(key), "keyHash", "\"key\"");
        assertThat(jdbc.queryForObject("select count(*) from tenant_api_key where key_hash = ?", Integer.class,
                ApiKeys.hash(key))).isEqualTo(1);
        asTenant(get(second.url()), key);
        asTenant(get(first.url()), key + "x");
        assertThat(output).doesNotContain(key, first.key(), adminKey, "Using generated security password");
    }

    @Test
    void letsTheAdminRotateAKey() throws Exception {
        String created = asAdmin(json(post(first.url() + "/api-keys"), "{\"label\":\"new\"}"))
                .andReturn().getResponse().getContentAsString();
        String newKey = JsonPath.read(created, "$.data.key");
        String keys = first.url() + "/api-keys/";

        asAdmin(delete(keys + first.keyId())).andExpect(status().isOk());
        // Revoking it again changes nothing
        asAdmin(delete(keys + first.keyId())).andExpect(status().isOk());

        asTenant(get(first.url()), first.key()).andExpect(jsonPath("$.errorCode").value("E013"));
        asTenant(get(first.url()), newKey).andExpect(status().isOk());
        // Another tenant's key id is not found through this tenant
        asAdmin(delete(keys + second.keyId()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("E016"));
    }

    @Test
    void refusesKeyManagementToTheTenantItself() throws Exception {
        String keys = first.url() + "/api-keys";
        for (MockHttpServletRequestBuilder request : List.of(json(post(keys), "{\"label\":\"mine\"}"), get(keys),
                delete(keys + "/" + first.keyId()))) {
            asTenant(request, first.key())
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("E014"));
        }

        assertThat(jdbc.queryForObject("select count(*) from tenant_api_key where tenant_id = ?"
                + " and revoked_at is null", Integer.class, first.id())).isEqualTo(1);
        asTenant(get(first.url()), first.key()).andExpect(status().isOk());
    }

    @Test
    void rejectsAnExpiryInThePast() throws Exception {
        asAdmin(json(post(first.url() + "/api-keys"), "{\"label\":\"a\",\"expiresAt\":\"2020-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("E005"));
    }

    @Test
    void recordsTheLastUseAtMostOnceAMinute() throws Exception {
        asTenant(get(first.url()), first.key()).andExpect(status().isOk());
        assertThat(lastUsedSecondsAgo()).isLessThan(10);

        setLastUsed("30 seconds");
        asTenant(get(first.url()), first.key()).andExpect(status().isOk());
        assertThat(lastUsedSecondsAgo()).isBetween(30, 40);

        setLastUsed("2 minutes");
        asTenant(get(first.url()), first.key()).andExpect(status().isOk());
        assertThat(lastUsedSecondsAgo()).isLessThan(10);
    }

    @Test
    void runsTheWholeFlowWithATenantKey() throws Exception {
        String url = first.url();
        asTenant(json(post(url + "/knowledge"),
                "{\"title\":\"Returns\",\"content\":\"45 days\",\"category\":\"policy\"}"), first.key())
                .andExpect(status().isCreated());
        String session = asTenant(json(post(url + "/sessions"), "{\"customerRef\":\"riya\"}"), first.key())
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String messages = url + "/sessions/" + JsonPath.read(session, "$.data.sessionId") + "/messages";

        asTenant(json(post(messages), "{\"message\":\"hi\"}"), first.key())
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.reply").value("Noted."));
        asTenant(json(post(messages), "{\"message\":\"hi\"}"), second.key())
                .andExpect(jsonPath("$.errorCode").value("E014"));
        asAdmin(delete(url + "/api-keys/" + first.keyId())).andExpect(status().isOk());
        asTenant(json(post(messages), "{\"message\":\"hi\"}"), first.key())
                .andExpect(jsonPath("$.errorCode").value("E013"));
        assertThat(GROQ.requests).hasSize(1);
    }

    @Test
    void keepsHealthAndDocsPublicAndSetsSecurityHeaders() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().doesNotExist("Set-Cookie"));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.tenantKey.name").value("X-API-Key"))
                .andExpect(jsonPath("$.components.securitySchemes.adminKey.name").value("X-Admin-Key"))
                .andExpect(content().string(containsString("E013")));
        mockMvc.perform(post("/actuator/health")).andExpect(status().isUnauthorized());
    }

    @Test
    void allowsNoCrossOriginRequestByDefault() throws Exception {
        mockMvc.perform(options(first.url()).header("Origin", "https://shop.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    private Tenant newTenant() throws Exception {
        String slug = "secured-" + SEQUENCE.incrementAndGet() + "-" + System.nanoTime();
        String response = asAdmin(json(post("/api/v1/tenants"),
                "{\"name\":\"Acme\",\"slug\":\"%s\",\"plan\":\"FREE\"}".formatted(slug)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(response, "$.data.id")).longValue();
        return new Tenant(id, ((Number) JsonPath.read(response, "$.data.apiKey.id")).longValue(),
                JsonPath.read(response, "$.data.apiKey.key"), "/api/v1/tenants/" + id);
    }

    private String url(String endpoint) {
        return endpoint.substring(endpoint.indexOf(' ') + 1)
                .replace("{tenantId}", Long.toString(first.id()))
                .replace("{keyId}", "1").replace("{entryId}", "1")
                .replace("{sessionId}", "52087bfb-5c2e-4426-8a64-84925d9453f5");
    }

    private MockHttpServletRequestBuilder call(String endpoint) {
        HttpMethod method = HttpMethod.valueOf(endpoint.substring(0, endpoint.indexOf(' ')));
        return json(request(method, url(endpoint)), "{}");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder builder) throws Exception {
        return mockMvc.perform(builder.header("X-Admin-Key", adminKey));
    }

    private ResultActions asTenant(MockHttpServletRequestBuilder builder, String key) throws Exception {
        return mockMvc.perform(builder.header("X-API-Key", key));
    }

    private void setLastUsed(String age) {
        jdbc.update("update tenant_api_key set last_used_at = now() - interval '" + age + "' where id = ?",
                first.keyId());
    }

    private int lastUsedSecondsAgo() {
        return jdbc.queryForObject("select extract(epoch from now() - last_used_at)::int from tenant_api_key"
                + " where id = ?", Integer.class, first.keyId());
    }
}
