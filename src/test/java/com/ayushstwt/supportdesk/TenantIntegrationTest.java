package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.ai.LlmClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import({TestcontainersConfiguration.class, TestAdminAccess.class})
@SpringBootTest
@AutoConfigureMockMvc
class TenantIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private LlmClient llmClient;

    @Test
    void createsAndReadsATenant() throws Exception {
        long id = createTenant("read-me");

        mockMvc.perform(get("/api/v1/tenants/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("read-me"))
                .andExpect(jsonPath("$.data.createdOn").isString())
                .andExpect(content().string(not(containsString("\"active\""))));
        mockMvc.perform(get("/api/v1/tenants?size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata.pageSize").value(1))
                .andExpect(jsonPath("$.metadata.currentPage").value(0));
        postTenant("read-me")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("E009"));
    }

    @Test
    void savesAndReadsPromptConfig() throws Exception {
        String url = "/api/v1/tenants/" + createTenant("config-me") + "/prompt-config";

        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customized").value(false));
        putConfig(url, "calm", "Hello {name}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("E005"))
                .andExpect(jsonPath("$.errors[0].field").value("systemTemplate"));
        putConfig(url, "calm", "Help {businessName}").andExpect(status().isOk());
        putConfig(url, "warm", "Help {businessName}").andExpect(status().isOk());
        mockMvc.perform(get(url))
                .andExpect(jsonPath("$.data.tone").value("warm"))
                .andExpect(jsonPath("$.data.customized").value(true));
    }

    @Test
    void repliesAndReportsProviderFailure() throws Exception {
        String url = "/api/v1/tenants/" + createTenant("chat-me") + "/chat";
        when(llmClient.complete(any(), contains("Test Business"), eq("hi {there}"))).thenReturn("Hello!");

        chat(url, "hi {there}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply").value("Hello!"));

        when(llmClient.complete(any(), anyString(), eq("fail"))).thenThrow(new RuntimeException("secret-endpoint down"));

        chat(url, "fail")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value("E008"))
                .andExpect(content().string(not(containsString("secret-endpoint"))));
    }

    @Test
    void publishesTheApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/tenants/{tenantId}/chat'].post").exists());
    }

    private long createTenant(String slug) throws Exception {
        String body = postTenant(slug)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.id");
        assertThat(id).isNotNull();
        return id.longValue();
    }

    private ResultActions postTenant(String slug) throws Exception {
        return mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test Business\",\"slug\":\"" + slug + "\",\"plan\":\"FREE\"}"));
    }

    private ResultActions putConfig(String url, String tone, String template) throws Exception {
        return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tone\":\"" + tone + "\",\"language\":\"English\",\"systemTemplate\":\"" + template + "\"}"));
    }

    private ResultActions chat(String url, String message) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + message + "\"}"));
    }
}
