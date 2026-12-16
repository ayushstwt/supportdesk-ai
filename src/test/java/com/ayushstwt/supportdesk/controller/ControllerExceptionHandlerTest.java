package com.ayushstwt.supportdesk.controller;

import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import com.ayushstwt.supportdesk.TestAdminAccess;
import com.ayushstwt.supportdesk.security.SecurityConfig;
import com.ayushstwt.supportdesk.security.SecurityErrorWriter;
import com.ayushstwt.supportdesk.service.ApiKeyService;
import org.springframework.context.annotation.Import;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.exception.ResourceNotFoundException;
import com.ayushstwt.supportdesk.service.TenantService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = TenantController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfig.class, SecurityErrorWriter.class, TestAdminAccess.class})
class ControllerExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private TenantService tenantService;

    @MockitoBean
    private ApiKeyService apiKeyService;

    @Test
    void returns404ForMissingTenant() throws Exception {
        when(tenantService.get(42L)).thenThrow(new ResourceNotFoundException(ErrorMessages.E001, 42L));

        mockMvc.perform(get("/api/v1/tenants/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value("E001"))
                .andExpect(jsonPath("$.message").value("Tenant with id 42 not found"))
                .andExpect(jsonPath("$.path").value("/api/v1/tenants/42"));
    }

    @Test
    void returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"slug\":\"Bad Slug\",\"plan\":\"FREE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("E005"))
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "slug")));
    }

    @Test
    void returns400WithFieldErrorForBadPageSize() throws Exception {
        mockMvc.perform(get("/api/v1/tenants?size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("E005"))
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    void returns500WithoutInternals() throws Exception {
        when(tenantService.get(1L)).thenThrow(new IllegalStateException("jdbc password leaked"));

        mockMvc.perform(get("/api/v1/tenants/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(content().string(not(containsString("jdbc"))));
    }

    @Test
    void keepsSpringClientErrorStatuses() throws Exception {
        mockMvc.perform(delete("/api/v1/tenants/1")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/api/v1/tenants/1/unknown")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/tenants/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("E005"));
        mockMvc.perform(post("/api/v1/tenants").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
