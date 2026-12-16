package com.ayushstwt.supportdesk;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** The settings that differ from the defaults: documentation switched off and one allowed origin. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "supportdesk.docs.public=false",
        "supportdesk.cors.allowed-origins=https://admin.example"
})
@AutoConfigureMockMvc
class SecuritySettingsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void hidesTheDocumentation() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void allowsOnlyTheConfiguredOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/tenants/1").header("Origin", "https://admin.example")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "X-API-Key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://admin.example"));
        mockMvc.perform(options("/api/v1/tenants/1").header("Origin", "https://other.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
