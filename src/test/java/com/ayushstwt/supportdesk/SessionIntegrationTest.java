package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.service.ChatSessionService;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import({TestcontainersConfiguration.class, TestAdminAccess.class})
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = {
        "spring.ai.openai.max-retries=0",
        "supportdesk.session.memory-window-messages=4",
        "supportdesk.session.sweep-interval=1h"
})
@AutoConfigureMockMvc
class SessionIntegrationTest {

    private static final FakeGroq GROQ = new FakeGroq();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ChatSessionService sessionService;

    private String tenantUrl;
    private String sessionId;
    private String sessionUrl;

    @DynamicPropertySource
    static void groq(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url", GROQ::baseUrl);
    }

    @AfterAll
    static void stopGroq() {
        GROQ.close();
    }

    @BeforeEach
    void createSession() throws Exception {
        GROQ.reset();
        tenantUrl = newTenant();
        sessionId = newSession(tenantUrl, "customer-1");
        sessionUrl = tenantUrl + "/sessions/" + sessionId;
    }

    @Test
    void createsMessagesAndCloses() throws Exception {
        send("hello").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply").value("Noted."))
                .andExpect(jsonPath("$.data.knowledgeEntriesUsed").value(0));
        mockMvc.perform(get(sessionUrl + "/messages"))
                .andExpect(jsonPath("$.data[*].role").value(contains("USER", "ASSISTANT")))
                .andExpect(jsonPath("$.data[*].content").value(contains("hello", "Noted.")))
                .andExpect(jsonPath("$.data[0].timestamp").isString());

        mockMvc.perform(post(sessionUrl + "/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.closedAt").isString());

        send("again").andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("E011"));
        mockMvc.perform(post(sessionUrl + "/close")).andExpect(jsonPath("$.errorCode").value("E011"));
        mockMvc.perform(get(sessionUrl + "/messages")).andExpect(jsonPath("$.metadata.totalItems").value(2));
    }

    @Test
    void recordsActivityOnEverySuccessfulMessage() throws Exception {
        setAge("last_activity_at", "10 minutes");

        send("hello").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select last_activity_at > now() - interval '1 minute' and lease_token is null"
                + " from chat_session where conversation_id = ?::uuid", Boolean.class, sessionId)).isTrue();
    }

    @Test
    void expiresAnIdleSessionWhenItIsUsed() throws Exception {
        setAge("last_activity_at", "31 minutes");

        send("hello").andExpect(status().isGone()).andExpect(jsonPath("$.errorCode").value("E003"));

        assertThat(statusOfSession()).isEqualTo("EXPIRED");
        send("hello").andExpect(jsonPath("$.errorCode").value("E003"));
        assertThat(GROQ.requests).isEmpty();
    }

    @Test
    void sweepExpiresIdleSessionsButSkipsLeasedOnes() throws Exception {
        String leasedId = newSession(tenantUrl, "customer-2");
        setAge("last_activity_at", "31 minutes");
        jdbc.update("update chat_session set last_activity_at = now() - interval '31 minutes',"
                + " lease_token = gen_random_uuid(), lease_until = now() + interval '1 minute'"
                + " where conversation_id = ?::uuid", leasedId);

        sessionService.sweep();

        assertThat(statusOfSession()).isEqualTo("EXPIRED");
        mockMvc.perform(get(tenantUrl + "/sessions/" + leasedId))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void sweepRemovesMessagesOnlyAfterTheRetentionPeriod() throws Exception {
        send("hello").andExpect(status().isOk());
        mockMvc.perform(post(sessionUrl + "/close")).andExpect(status().isOk());

        sessionService.sweep();
        assertThat(storedRows("ai_session_event", "session_id")).isEqualTo(2);

        setAge("closed_at", "31 days");
        sessionService.sweep();

        assertThat(storedRows("ai_session_event", "session_id")).isZero();
        assertThat(storedRows("ai_session_index", "session_id")).isZero();
        assertThat(storedRows("ai_session", "id")).isZero();
        mockMvc.perform(get(sessionUrl)).andExpect(jsonPath("$.data.status").value("CLOSED"));
        mockMvc.perform(get(sessionUrl + "/messages")).andExpect(jsonPath("$.data").value(empty()));
    }

    @Test
    void hidesSessionsOfOtherTenants() throws Exception {
        String foreign = newTenant() + "/sessions/" + sessionId;
        for (ResultActions result : List.of(
                mockMvc.perform(get(foreign)),
                mockMvc.perform(get(foreign + "/messages")),
                mockMvc.perform(post(foreign + "/close")),
                send(foreign, "hello"),
                mockMvc.perform(get(tenantUrl + "/sessions/" + UUID.randomUUID())))) {
            result.andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("E002"));
        }
        assertThat(statusOfSession()).isEqualTo("ACTIVE");
    }

    @Test
    void sendsOnlyTheLastMessagesOfTheWindow() throws Exception {
        for (int i = 1; i <= 5; i++) {
            send("question " + i).andExpect(status().isOk());
        }

        String request = GROQ.lastRequest();
        List<String> roles = JsonPath.read(request, "$.messages[*].role");
        List<String> texts = JsonPath.read(request, "$.messages[1:].content");
        assertThat(roles).containsExactly("system", "user", "assistant", "user", "assistant", "user");
        assertThat(texts).containsExactly("question 3", "Noted.", "question 4", "Noted.", "question 5");
    }

    @Test
    void pagesTheHistory() throws Exception {
        IntStream.rangeClosed(1, 3).forEach(i -> {
            try {
                send("question " + i).andExpect(status().isOk());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });

        mockMvc.perform(get(sessionUrl + "/messages?page=1&size=4"))
                .andExpect(jsonPath("$.data[*].content").value(contains("question 3", "Noted.")))
                .andExpect(jsonPath("$.metadata.currentPage").value(1))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(6));
    }

    @Test
    void appliesKnowledgeChangesAndNeverStoresThePrompt() throws Exception {
        send("hello").andExpect(status().isOk());
        assertThat(GROQ.lastRequest()).doesNotContain("Zebra gate");

        mockMvc.perform(post(tenantUrl + "/knowledge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Entrance\",\"content\":\"Use the Zebra gate.\",\"category\":\"general\"}"))
                .andExpect(status().isCreated());
        send("where do I enter?").andExpect(jsonPath("$.data.knowledgeEntriesUsed").value(1));

        assertThat(GROQ.lastRequest()).contains("Zebra gate");
        String stored = String.join("\n", jdbc.queryForList("select concat_ws(' ', message_type, message_content,"
                + " payload, metadata) from ai_session_event where session_id = ?", String.class, sessionId));
        assertThat(stored).contains("where do I enter?")
                .doesNotContain("Zebra gate", "KNOWLEDGE_START", "reference data", "support assistant", "SYSTEM",
                        "HiddenReasoning", "reasoning");
    }

    @Test
    void statelessChatStoresNothing() throws Exception {
        long before = jdbc.queryForObject("select count(*) from ai_session_event", Long.class);

        send(tenantUrl + "/chat", "", "hello").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from ai_session_event", Long.class)).isEqualTo(before);
    }

    @Test
    void forgetsTheMessageOfAFailedOrEmptyReply() throws Exception {
        send("first").andExpect(status().isOk());
        GROQ.status = 500;
        send("broken").andExpect(status().isBadGateway()).andExpect(jsonPath("$.errorCode").value("E008"));
        GROQ.status = 200;
        GROQ.reply = "";
        send("silent").andExpect(jsonPath("$.errorCode").value("E008"));
        GROQ.reply = "Noted.";

        send("second").andExpect(status().isOk());

        mockMvc.perform(get(sessionUrl + "/messages"))
                .andExpect(jsonPath("$.data[*].content").value(contains("first", "Noted.", "second", "Noted.")));
        assertThat(GROQ.lastRequest()).doesNotContain("broken", "silent");
    }

    @Test
    void rejectsASecondMessageWhileOneIsInProgress() throws Exception {
        GROQ.gate = new CountDownLatch(1);
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return send("slow").andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        for (int i = 0; i < 200 && GROQ.requests.isEmpty(); i++) {
            Thread.sleep(50);
        }

        send("impatient").andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("E012"));

        GROQ.gate.countDown();
        assertThat(first.join()).isEqualTo(200);
        send("next").andExpect(status().isOk());
    }

    @Test
    void takesOverAnExpiredLease() throws Exception {
        jdbc.update("update chat_session set lease_token = gen_random_uuid(),"
                + " lease_until = now() - interval '1 second' where conversation_id = ?::uuid", sessionId);

        send("hello").andExpect(status().isOk());
    }

    @Test
    void neverLogsMessageContents(CapturedOutput output) throws Exception {
        GROQ.reply = "PrivateReply";
        send("PrivateQuestion").andExpect(status().isOk());
        GROQ.status = 500;
        send("PrivateFailure").andExpect(status().isBadGateway());
        mockMvc.perform(post(sessionUrl + "/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": PrivateGarbage}"))
                .andExpect(status().isBadRequest());

        assertThat(output.getAll())
                .doesNotContain("PrivateQuestion", "PrivateReply", "PrivateFailure", "PrivateGarbage");
    }

    @Test
    void validatesInputAndFiltersTheList() throws Exception {
        send("x".repeat(4001)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("E005"));
        mockMvc.perform(post(tenantUrl + "/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerRef\":\" \"}"))
                .andExpect(status().isBadRequest());
        String second = newSession(tenantUrl, "customer-2");
        mockMvc.perform(post(tenantUrl + "/sessions/" + second + "/close")).andExpect(status().isOk());

        mockMvc.perform(get(tenantUrl + "/sessions?status=CLOSED"))
                .andExpect(jsonPath("$.data[*].sessionId").value(contains(second)));
        mockMvc.perform(get(tenantUrl + "/sessions?customerRef=customer-1&status=ACTIVE"))
                .andExpect(jsonPath("$.data[*].sessionId").value(contains(sessionId)))
                .andExpect(jsonPath("$.metadata.totalItems").value(1));
        mockMvc.perform(get(tenantUrl + "/sessions?status=UNKNOWN")).andExpect(status().isBadRequest());
    }

    private ResultActions send(String message) throws Exception {
        return send(sessionUrl, message);
    }

    private ResultActions send(String url, String message) throws Exception {
        return send(url, "/messages", message);
    }

    private ResultActions send(String url, String suffix, String message) throws Exception {
        return mockMvc.perform(post(url + suffix).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + message + "\"}"));
    }

    private String newTenant() throws Exception {
        String body = mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Acme\",\"slug\":\"" + UUID.randomUUID() + "\",\"plan\":\"FREE\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.id");
        return "/api/v1/tenants/" + id;
    }

    private String newSession(String tenant, String customerRef) throws Exception {
        String body = mockMvc.perform(post(tenant + "/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerRef\":\"" + customerRef + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.sessionId");
    }

    private void setAge(String column, String age) {
        jdbc.update("update chat_session set " + column + " = now() - interval '" + age
                + "' where conversation_id = ?::uuid", sessionId);
    }

    private String statusOfSession() {
        return jdbc.queryForObject("select status from chat_session where conversation_id = ?::uuid",
                String.class, sessionId);
    }

    private long storedRows(String table, String column) {
        return jdbc.queryForObject("select count(*) from " + table + " where " + column + " = ?",
                Long.class, sessionId);
    }
}
