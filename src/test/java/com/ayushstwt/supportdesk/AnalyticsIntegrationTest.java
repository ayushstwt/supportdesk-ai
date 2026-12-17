package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.repository.AuditLogRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The retention is long, so that the background sweep never removes the fixed dates used here. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"supportdesk.audit.retention=36500", "supportdesk.usage.retention=36500"})
@AutoConfigureMockMvc
class AnalyticsIntegrationTest {

    private static final String RANGE = "?from=2026-03-01&to=2026-03-04";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    JdbcTemplate jdbc;
    @Value("${supportdesk.security.admin-api-key}")
    private String adminKey;

    private Tenant tenant;

    private record Tenant(long id, String key) {
    }

    @BeforeEach
    void createTenant() throws Exception {
        tenant = newTenant();
    }

    @Test
    void summarizesEveryOutcome() throws Exception {
        seedKnownDays(tenant.id());

        analytics("/summary" + RANGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.from").value("2026-03-01"))
                .andExpect(jsonPath("$.data.to").value("2026-03-04"))
                .andExpect(jsonPath("$.data.totalRequests").value(9))
                .andExpect(jsonPath("$.data.successCount").value(4))
                .andExpect(jsonPath("$.data.blockedByGuardrailCount").value(2))
                .andExpect(jsonPath("$.data.rateLimitedCount").value(1))
                .andExpect(jsonPath("$.data.providerErrorCount").value(1))
                .andExpect(jsonPath("$.data.clientCancelledCount").value(1))
                .andExpect(jsonPath("$.data.successRate").value(0.4444))
                .andExpect(jsonPath("$.data.promptTokens").value(100))
                .andExpect(jsonPath("$.data.completionTokens").value(40))
                .andExpect(jsonPath("$.data.totalTokens").value(140))
                // 100, 200, 300 and 400 ms; the slow failure is left out
                .andExpect(jsonPath("$.data.averageLatencyMs").value(250.0))
                .andExpect(jsonPath("$.data.p95LatencyMs").value(385.0))
                .andExpect(jsonPath("$.data.piiMaskedTotal").value(8))
                .andExpect(jsonPath("$.data.sessionsStarted").value(2));
    }

    @Test
    void listsEveryDayIncludingThoseWithoutActivity() throws Exception {
        seedKnownDays(tenant.id());

        analytics("/daily" + RANGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].date").value("2026-03-01"))
                .andExpect(jsonPath("$.data[0].requests").value(3))
                .andExpect(jsonPath("$.data[0].successCount").value(2))
                .andExpect(jsonPath("$.data[0].totalTokens").value(70))
                .andExpect(jsonPath("$.data[0].averageLatencyMs").value(150.0))
                .andExpect(jsonPath("$.data[0].usage.requestCount").value(2))
                .andExpect(jsonPath("$.data[0].usage.promptTokens").value(50))
                .andExpect(jsonPath("$.data[0].usage.completionTokens").value(20))
                .andExpect(jsonPath("$.data[0].usage.totalTokens").value(70))
                .andExpect(jsonPath("$.data[1].date").value("2026-03-02"))
                .andExpect(jsonPath("$.data[1].requests").value(0))
                .andExpect(jsonPath("$.data[1].successCount").value(0))
                .andExpect(jsonPath("$.data[1].totalTokens").value(0))
                .andExpect(jsonPath("$.data[1].averageLatencyMs").isEmpty())
                .andExpect(jsonPath("$.data[1].usage").isEmpty())
                .andExpect(jsonPath("$.data[2].date").value("2026-03-03"))
                .andExpect(jsonPath("$.data[2].requests").value(4))
                .andExpect(jsonPath("$.data[2].averageLatencyMs").value(350.0))
                .andExpect(jsonPath("$.data[2].usage").isEmpty())
                // A day with calls, but none that succeeded
                .andExpect(jsonPath("$.data[3].date").value("2026-03-04"))
                .andExpect(jsonPath("$.data[3].requests").value(2))
                .andExpect(jsonPath("$.data[3].averageLatencyMs").isEmpty());
    }

    @Test
    void putsCallsIntoUtcDays() throws Exception {
        for (String time : List.of("2026-03-01T23:59:59.999999Z", "2026-03-02T00:00:00Z",
                // Midnight in Kolkata, on both sides
                "2026-03-02T18:29:59.999999Z", "2026-03-02T18:30:00Z",
                "2026-03-02T23:59:59.999999Z", "2026-03-03T00:00:00Z")) {
            audit(tenant.id(), time, "SUCCESS", 1, 0, 10, 0);
            session(tenant.id(), time);
        }
        usage(tenant.id(), "2026-03-02", 4, 0);

        analytics("/daily?from=2026-03-01&to=2026-03-03")
                .andExpect(jsonPath("$.data[*].date").value(contains("2026-03-01", "2026-03-02", "2026-03-03")))
                .andExpect(jsonPath("$.data[*].requests").value(contains(1, 4, 1)))
                .andExpect(jsonPath("$.data[0].usage").isEmpty())
                .andExpect(jsonPath("$.data[1].usage.totalTokens").value(4))
                .andExpect(jsonPath("$.data[2].usage").isEmpty());
        analytics("/summary?from=2026-03-02&to=2026-03-02")
                .andExpect(jsonPath("$.data.totalRequests").value(4))
                .andExpect(jsonPath("$.data.sessionsStarted").value(4));
    }

    @Test
    void bucketsBothTimestampTypesByUtcDay() {
        assertThat(jdbc.queryForList("""
                select table_name || '.' || column_name || ' ' || data_type from information_schema.columns
                where (table_name, column_name) in (('audit_log', 'created_on'), ('chat_session', 'created_on'),
                                                    ('usage_record', 'usage_date'))
                """, String.class)).containsExactlyInAnyOrder(
                "audit_log.created_on timestamp with time zone",
                "chat_session.created_on timestamp with time zone",
                "usage_record.usage_date date");

        for (String type : List.of("timestamp", "timestamptz")) {
            String suffix = type.equals("timestamptz") ? "+00" : "";
            assertThat(jdbc.queryForList("select (" + AuditLogRepository.UTC_DAY + ")::text from (values"
                    + " (1, " + type + " '2026-03-01 23:59:59.999999" + suffix + "'),"
                    + " (2, " + type + " '2026-03-02 00:00:00" + suffix + "'),"
                    + " (3, " + type + " '2026-03-02 18:30:00" + suffix + "')) as t(n, created_on) order by n",
                    String.class)).as(type).containsExactly("2026-03-01", "2026-03-02", "2026-03-02");
        }
    }

    @Test
    void returnsNullRatesWithoutRequests() throws Exception {
        analytics("/summary" + RANGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRequests").value(0))
                .andExpect(jsonPath("$.data.totalTokens").value(0))
                .andExpect(jsonPath("$.data.piiMaskedTotal").value(0))
                .andExpect(jsonPath("$.data.sessionsStarted").value(0))
                .andExpect(jsonPath("$.data.successRate").isEmpty())
                .andExpect(jsonPath("$.data.averageLatencyMs").isEmpty())
                .andExpect(jsonPath("$.data.p95LatencyMs").isEmpty());
    }

    @Test
    void defaultsToTheLastSevenDays() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        String body = analytics("/summary").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(LocalDate.parse(JsonPath.read(body, "$.data.to"))).isBetween(today, today.plusDays(1));
        assertThat(LocalDate.parse(JsonPath.read(body, "$.data.from"))).isBetween(today.minusDays(6), today.minusDays(5));
        analytics("/daily").andExpect(jsonPath("$.data.length()").value(7));
    }

    @Test
    void leavesOutSoftDeletedRows() throws Exception {
        seedKnownDays(tenant.id());
        jdbc.update("update audit_log set is_deleted = true where tenant_id = ?", tenant.id());
        jdbc.update("update chat_session set is_deleted = true where tenant_id = ?", tenant.id());
        jdbc.update("update usage_record set is_deleted = true where tenant_id = ?", tenant.id());

        analytics("/summary" + RANGE)
                .andExpect(jsonPath("$.data.totalRequests").value(0))
                .andExpect(jsonPath("$.data.sessionsStarted").value(0));
        analytics("/daily" + RANGE)
                .andExpect(jsonPath("$.data[0].requests").value(0))
                .andExpect(jsonPath("$.data[0].usage").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "from=2026-03-02&to=2026-03-01, from",
            "from=2026-01-01&to=2026-04-01, to",
            "from=2999-01-01&to=2999-01-02, from",
            "from=2999-01-01, from",
            "from=-5000-01-01&to=-5000-01-02, to"})
    void rejectsAnInvalidRange(String query, String field) throws Exception {
        for (String endpoint : List.of("/summary?", "/daily?")) {
            analytics(endpoint + query)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("E005"))
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.errors[0].field").value(field));
        }
        // Exactly the maximum is accepted
        analytics("/daily?from=2026-01-01&to=2026-03-31").andExpect(jsonPath("$.data.length()").value(90));
    }

    @ParameterizedTest
    @ValueSource(strings = {"01-03-2026", "2026-02-30", "yesterday", "2026-03-01T00:00:00Z"})
    void rejectsABadDate(String date) throws Exception {
        for (String endpoint : List.of("/summary?from=", "/daily?to=")) {
            analytics(endpoint + date)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("E005"));
        }
    }

    @Test
    void neverMixesTenants() throws Exception {
        Tenant other = newTenant();
        seedKnownDays(other.id());
        audit(tenant.id(), "2026-03-01T10:00:00Z", "SUCCESS", 1, 1, 10, 0);

        analytics("/summary" + RANGE)
                .andExpect(jsonPath("$.data.totalRequests").value(1))
                .andExpect(jsonPath("$.data.totalTokens").value(2))
                .andExpect(jsonPath("$.data.sessionsStarted").value(0));
        analytics("/daily" + RANGE)
                .andExpect(jsonPath("$.data[0].requests").value(1))
                .andExpect(jsonPath("$.data[0].usage").isEmpty())
                .andExpect(jsonPath("$.data[2].requests").value(0));
    }

    @Test
    void allowsTheAdminAndTheTenantItself() throws Exception {
        Tenant other = newTenant();
        for (String endpoint : List.of("/summary", "/daily")) {
            String url = "/api/v1/tenants/" + tenant.id() + "/analytics" + endpoint;
            mockMvc.perform(get(url).header("X-API-Key", tenant.key())).andExpect(status().isOk());
            mockMvc.perform(get(url).header("X-Admin-Key", adminKey)).andExpect(status().isOk());
            mockMvc.perform(get(url).header("X-API-Key", other.key()))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("E014"));
            mockMvc.perform(get(url))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("E013"));
            mockMvc.perform(get("/api/v1/tenants/999999/analytics" + endpoint).header("X-Admin-Key", adminKey))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("E001"));
        }
    }

    @Test
    void returnsOnlyTheDocumentedFields() throws Exception {
        seedKnownDays(tenant.id());

        String summary = analytics("/summary" + RANGE).andReturn().getResponse().getContentAsString();
        String daily = analytics("/daily" + RANGE).andReturn().getResponse().getContentAsString();

        assertThat(keys(summary, "$")).containsExactlyInAnyOrder("status", "message", "data", "timestamp");
        assertThat(keys(summary, "$.data")).containsExactlyInAnyOrder("from", "to", "totalRequests", "successCount",
                "blockedByGuardrailCount", "rateLimitedCount", "providerErrorCount", "clientCancelledCount", "successRate",
                "promptTokens", "completionTokens", "totalTokens", "averageLatencyMs", "p95LatencyMs", "piiMaskedTotal",
                "sessionsStarted");
        assertThat(keys(daily, "$")).containsExactlyInAnyOrder("status", "message", "data", "timestamp");
        for (int day = 0; day < 4; day++) {
            assertThat(keys(daily, "$.data[" + day + "]")).containsExactlyInAnyOrder("date", "requests",
                    "successCount", "totalTokens", "averageLatencyMs", "usage");
        }
        assertThat(keys(daily, "$.data[0].usage")).containsExactlyInAnyOrder("requestCount", "promptTokens",
                "completionTokens", "totalTokens");
        List<String> sessionIds = jdbc.queryForList(
                "select conversation_id::text from chat_session where tenant_id = ?", String.class, tenant.id());
        assertThat(sessionIds).isNotEmpty();
        assertThat(summary + daily).doesNotContain("private-customer").doesNotContain(sessionIds);
    }

    @Test
    void documentsBothEndpointsWithExamples() throws Exception {
        for (String endpoint : List.of("summary", "daily")) {
            String operation = "$.paths['/api/v1/tenants/{tenantId}/analytics/" + endpoint + "'].get";
            mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(jsonPath(operation + ".parameters[?(@.name == 'from')].example").isNotEmpty())
                    .andExpect(jsonPath(operation + ".parameters[?(@.name == 'to')].example").isNotEmpty())
                    .andExpect(jsonPath(operation + ".responses['200'].content['application/json'].schema")
                            .isNotEmpty())
                    .andExpect(jsonPath(operation + ".responses['200'].content['application/json']"
                            + "['example', 'examples']").isNotEmpty())
                    .andExpect(jsonPath(operation + ".responses['400'].content['application/json']"
                            + "['example', 'examples']").isNotEmpty());
        }
    }

    @Test
    void aggregatesHundredsOfRowsThroughTheIndex() throws Exception {
        // 30 rows a day for 10 days. Of every 10 rows, one is blocked, one limited and one failed
        jdbc.update("""
                insert into audit_log (tenant_id, action, outcome, prompt_tokens, completion_tokens, latency_ms,
                                       pii_masked_count, created_on, updated_on)
                select ?, 'CHAT_STATELESS',
                       (array['BLOCKED_GUARDRAIL', 'RATE_LIMITED', 'PROVIDER_ERROR'])[n % 10 + 1],
                       0, 0, n, n % 2, ts, ts
                from generate_series(1, 300) as n,
                     lateral (select timestamptz '2026-03-01 00:00:00+00' + (n - 1) * interval '48 minutes') as t(ts)
                where n % 10 < 3
                union all
                select ?, 'CHAT_STATELESS', 'SUCCESS', n, 2, n * n, n % 2, ts, ts
                from generate_series(1, 300) as n,
                     lateral (select timestamptz '2026-03-01 00:00:00+00' + (n - 1) * interval '48 minutes') as t(ts)
                where n % 10 >= 3
                """, tenant.id(), tenant.id());
        for (int i = 0; i < 20; i++) {
            jdbc.update("""
                    insert into audit_log (tenant_id, action, outcome, latency_ms, created_on, updated_on)
                    select ?, 'CHAT_STATELESS', 'SUCCESS', 5, ts, ts
                    from generate_series(1, 1000) as n,
                         lateral (select timestamptz '2026-01-01 00:00:00+00' + n * interval '3 hours') as t(ts)
                    """, newTenant().id());
        }
        jdbc.execute("analyze audit_log");

        long[] latencies = LongStream.rangeClosed(1, 300).filter(n -> n % 10 >= 3).map(n -> n * n).toArray();
        long prompt = LongStream.rangeClosed(1, 300).filter(n -> n % 10 >= 3).sum();
        double position = 0.95 * (latencies.length - 1);
        int below = (int) position;
        double p95 = latencies[below] + (position - below) * (latencies[below + 1] - latencies[below]);

        String body = analytics("/summary?from=2026-03-01&to=2026-03-10")
                .andExpect(jsonPath("$.data.totalRequests").value(300))
                .andExpect(jsonPath("$.data.successCount").value(210))
                .andExpect(jsonPath("$.data.blockedByGuardrailCount").value(30))
                .andExpect(jsonPath("$.data.rateLimitedCount").value(30))
                .andExpect(jsonPath("$.data.providerErrorCount").value(30))
                .andExpect(jsonPath("$.data.successRate").value(0.7))
                .andExpect(jsonPath("$.data.promptTokens").value(prompt))
                .andExpect(jsonPath("$.data.completionTokens").value(420))
                .andExpect(jsonPath("$.data.piiMaskedTotal").value(150))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Double>read(body, "$.data.p95LatencyMs")).isCloseTo(p95, within(0.051));
        assertThat(JsonPath.<Double>read(body, "$.data.averageLatencyMs"))
                .isCloseTo(LongStream.of(latencies).average().orElseThrow(), within(0.051));
        analytics("/daily?from=2026-03-01&to=2026-03-10")
                .andExpect(jsonPath("$.data[?(@.requests == 30 && @.successCount == 21)].date")
                        .value(hasSize(10)));

        for (String query : List.of("summarize", "summarizeByDay")) {
            assertThat(explain(query)).contains("ix_audit_log_tenant_created").doesNotContain("Seq Scan on audit_log");
        }
    }

    // Explains the statement the application runs, not a copy of it
    private String explain(String method) {
        String sql = List.of(AuditLogRepository.class.getMethods()).stream()
                .filter(candidate -> candidate.getName().equals(method)).findFirst().orElseThrow()
                .getAnnotation(Query.class).value();
        return String.join("\n", new NamedParameterJdbcTemplate(jdbc).queryForList("explain (analyze, buffers) " + sql,
                Map.of("tenantId", tenant.id(), "first", LocalDate.parse("2026-03-01"),
                        "last", LocalDate.parse("2026-03-10"), "start", utc("2026-03-01T00:00:00Z"),
                        "end", utc("2026-03-11T00:00:00Z")), String.class));
    }

    /** Three days with calls, one without, and rows just outside the range. */
    private void seedKnownDays(long tenantId) {
        audit(tenantId, "2026-02-28T23:59:59Z", "SUCCESS", 900, 900, 9000, 9);
        audit(tenantId, "2026-03-01T00:00:00Z", "SUCCESS", 20, 10, 100, 1);
        audit(tenantId, "2026-03-01T12:00:00Z", "SUCCESS", 30, 10, 200, 2);
        audit(tenantId, "2026-03-01T13:00:00Z", "BLOCKED_GUARDRAIL", 0, 0, 1, 0);
        audit(tenantId, "2026-03-03T09:00:00Z", "SUCCESS", 25, 10, 400, 0);
        audit(tenantId, "2026-03-03T10:00:00Z", "SUCCESS", 25, 10, 300, 0);
        audit(tenantId, "2026-03-03T11:00:00Z", "RATE_LIMITED", 0, 0, 2, 2);
        audit(tenantId, "2026-03-03T12:00:00Z", "PROVIDER_ERROR", 0, 0, 30000, 3);
        audit(tenantId, "2026-03-04T10:00:00Z", "CLIENT_CANCELLED", 0, 0, 50, 0);
        audit(tenantId, "2026-03-04T23:59:59Z", "BLOCKED_GUARDRAIL", 0, 0, 1, 0);
        audit(tenantId, "2026-03-05T00:00:00Z", "SUCCESS", 900, 900, 9000, 9);
        session(tenantId, "2026-02-28T23:59:59Z");
        session(tenantId, "2026-03-01T00:00:00Z");
        session(tenantId, "2026-03-04T23:59:59Z");
        session(tenantId, "2026-03-05T00:00:00Z");
        usage(tenantId, "2026-03-01", 50, 20);
    }

    private void audit(long tenantId, String time, String outcome, int prompt, int completion, long latency,
                       int masked) {
        jdbc.update("""
                insert into audit_log (tenant_id, action, outcome, prompt_tokens, completion_tokens, latency_ms,
                                       pii_masked_count, created_on, updated_on)
                values (?, 'CHAT_STATELESS', ?, ?, ?, ?, ?, ?, ?)
                """, tenantId, outcome, prompt, completion, latency, masked, utc(time), utc(time));
    }

    private void session(long tenantId, String time) {
        jdbc.update("""
                insert into chat_session (tenant_id, customer_ref, conversation_id, status, last_activity_at,
                                          created_on, updated_on)
                values (?, 'private-customer', ?, 'ACTIVE', ?, ?, ?)
                """, tenantId, UUID.randomUUID(), utc(time), utc(time), utc(time));
    }

    private void usage(long tenantId, String date, long prompt, long completion) {
        jdbc.update("""
                insert into usage_record (tenant_id, usage_date, prompt_tokens, completion_tokens, total_tokens,
                                          request_count, created_on, updated_on)
                values (?, ?, ?, ?, ?, 2, now(), now())
                """, tenantId, LocalDate.parse(date), prompt, completion, prompt + completion);
    }

    private static OffsetDateTime utc(String time) {
        return Instant.parse(time).atOffset(ZoneOffset.UTC);
    }

    private static Set<String> keys(String json, String path) {
        return JsonPath.<Map<String, Object>>read(json, path).keySet();
    }

    private ResultActions analytics(String pathAndQuery) throws Exception {
        return mockMvc.perform(get("/api/v1/tenants/" + tenant.id() + "/analytics" + pathAndQuery)
                .header("X-API-Key", tenant.key()));
    }

    private Tenant newTenant() throws Exception {
        String response = mockMvc.perform(post("/api/v1/tenants").header("X-Admin-Key", adminKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Acme\",\"slug\":\"analytics-%s\",\"plan\":\"FREE\"}"
                                .formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Tenant(((Number) JsonPath.read(response, "$.data.id")).longValue(),
                JsonPath.read(response, "$.data.apiKey.key"));
    }
}
