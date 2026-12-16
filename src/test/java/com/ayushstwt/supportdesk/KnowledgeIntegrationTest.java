package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.ai.LlmClient;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Small limits: each short entry below is estimated at 9 tokens. */
@Import({TestcontainersConfiguration.class, TestAdminAccess.class})
@SpringBootTest(properties = {
        "supportdesk.knowledge.max-entry-tokens=50",
        "supportdesk.knowledge.max-total-tokens-per-tenant=100",
        "supportdesk.knowledge.max-stuffed-tokens=20"
})
@AutoConfigureMockMvc
class KnowledgeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private LlmClient llmClient;

    private String tenantUrl;
    private String url;

    @BeforeEach
    void createTenant() throws Exception {
        tenantUrl = newTenant();
        url = tenantUrl + "/knowledge";
    }

    @Test
    void createsReadsUpdatesAndSoftDeletes() throws Exception {
        long id = create("Hours", "Open 9 to 6 on weekdays", "general", 0);

        mockMvc.perform(get(url + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Hours"))
                .andExpect(jsonPath("$.data.tokenEstimate").value(9));
        send(put(url + "/" + id), "Hours", "Open 10 to 4 on weekdays and also on Saturdays", "general", 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priority").value(2))
                .andExpect(jsonPath("$.data.tokenEstimate").value(15));
        mockMvc.perform(delete(url + "/" + id)).andExpect(status().isNoContent());

        mockMvc.perform(get(url + "/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("E010"));
        mockMvc.perform(get(url)).andExpect(jsonPath("$.data").value(empty()));
        mockMvc.perform(get(url + "/preview")).andExpect(jsonPath("$.data.entriesUsed").value(empty()));
        assertThat(jdbcTemplate.queryForObject("select is_deleted from knowledge_entry where id = ?",
                Boolean.class, id)).isTrue();
        // The title is free again
        create("Hours", "Open 9 to 6 on weekdays", "general", 0);
    }

    @Test
    void filtersByCategoryAndKeepsTenantsApart() throws Exception {
        long id = create("Hours", "Open 9 to 6", "general", 0);
        create("Returns", "30 days", "policy", 0);

        mockMvc.perform(get(url + "?category=policy&size=1"))
                .andExpect(jsonPath("$.data[*].title").value(contains("Returns")))
                .andExpect(jsonPath("$.metadata.totalItems").value(1));
        mockMvc.perform(get(newTenant() + "/knowledge/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("E010"));
        mockMvc.perform(get("/api/v1/tenants/999999/knowledge"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("E001"));
    }

    @Test
    void rejectsDuplicateTitles() throws Exception {
        create("Hours", "Open 9 to 6", "general", 0);
        long other = create("Returns", "30 days", "policy", 0);

        send(post(url), "Hours", "Other", "general", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("E009"));
        send(put(url + "/" + other), "Hours", "Other", "general", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("E009"));
    }

    @Test
    void enforcesEntryAndTenantLimitsOnCreateAndUpdate() throws Exception {
        send(post(url), "Huge", "x".repeat(400), "general", 0)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("E004"));
        long id = create("A", "x".repeat(150), "general", 0);
        create("B", "x".repeat(150), "general", 0);

        send(post(url), "C", "x".repeat(150), "general", 0)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Knowledge exceeds the per-tenant limit of 100 tokens"));
        send(put(url + "/" + id), "A", "x".repeat(400), "general", 0)
                .andExpect(status().isUnprocessableContent());
        // Replacing an entry does not count its old size
        send(put(url + "/" + id), "A", "y".repeat(150), "general", 0).andExpect(status().isOk());
    }

    @Test
    void concurrentCreatesCannotExceedTheTenantLimit() throws Exception {
        try (var executor = Executors.newFixedThreadPool(5)) {
            List<Future<Integer>> results = executor.invokeAll(IntStream.range(0, 5)
                    .<java.util.concurrent.Callable<Integer>>mapToObj(i -> () ->
                            send(post(url), "Entry " + i, "x".repeat(150), "general", 0)
                                    .andReturn().getResponse().getStatus())
                    .toList());

            List<Integer> statuses = new java.util.ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsExactlyInAnyOrder(201, 201, 422, 422, 422);
        }
    }

    @Test
    void previewReflectsEveryChange() throws Exception {
        long id = create("Hours", "Open 9 to 6 on weekdays", "general", 2);
        create("Returns", "30 days with a receipt", "policy", 1);

        preview().andExpect(jsonPath("$.data.entriesUsed").value(contains("Hours", "Returns")))
                .andExpect(jsonPath("$.data.context").value(containsString("Open 9 to 6")));
        create("Warranty", "One year on all goods", "policy", 3);
        preview().andExpect(jsonPath("$.data.entriesUsed").value(contains("Warranty", "Hours")))
                .andExpect(jsonPath("$.data.entriesDropped").value(contains("Returns")));
        send(put(url + "/" + id), "Hours", "Open 10 to 4 on weekdays", "general", 2).andExpect(status().isOk());
        preview().andExpect(jsonPath("$.data.context").value(containsString("Open 10 to 4")));
        mockMvc.perform(delete(url + "/" + id)).andExpect(status().isNoContent());
        preview().andExpect(jsonPath("$.data.context").value(not(containsString("Open 10 to 4"))));
    }

    @Test
    void chatReportsStuffingWithoutReturningTheKnowledge() throws Exception {
        create("Hours", "Open 9 to 6 on weekdays", "general", 2);
        create("Returns", "30 days with a receipt", "policy", 1);
        create("Warranty", "One year on all goods", "policy", 0);
        when(llmClient.complete(any(), anyString(), eq("hi"))).thenReturn("Hello!");

        mockMvc.perform(post(tenantUrl + "/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.knowledgeEntriesUsed").value(2))
                .andExpect(jsonPath("$.data.knowledgeTokensEstimated").value(18))
                .andExpect(jsonPath("$.data.knowledgeTruncated").value(true))
                .andExpect(content().string(not(containsString("receipt"))));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).complete(any(), prompt.capture(), eq("hi"));
        assertThat(prompt.getValue())
                .contains("Open 9 to 6 on weekdays", "30 days with a receipt")
                .doesNotContain("One year on all goods");
    }

    private ResultActions preview() throws Exception {
        return mockMvc.perform(get(url + "/preview")).andExpect(status().isOk());
    }

    private String newTenant() throws Exception {
        String body = mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Acme\",\"slug\":\"" + UUID.randomUUID() + "\",\"plan\":\"FREE\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.id");
        return "/api/v1/tenants/" + id;
    }

    private long create(String title, String text, String category, int priority) throws Exception {
        String body = send(post(url), title, text, category, priority)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.id");
        return id.longValue();
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String title, String text, String category, int priority) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(
                "{\"title\":\"%s\",\"content\":\"%s\",\"category\":\"%s\",\"priority\":%d}"
                        .formatted(title, text, category, priority)));
    }
}
