package com.ayushstwt.supportdesk;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Sends the admin key with every request, for tests that are not about access control. */
@TestConfiguration(proxyBeanMethods = false)
public class TestAdminAccess {

    @Bean
    MockMvcBuilderCustomizer adminKey(@Value("${supportdesk.security.admin-api-key}") String key) {
        return builder -> builder.defaultRequest(MockMvcRequestBuilders.get("/").header("X-Admin-Key", key));
    }
}
