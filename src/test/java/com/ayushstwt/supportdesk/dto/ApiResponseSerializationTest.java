package com.ayushstwt.supportdesk.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ApiResponseSerializationTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void responsesNeverExposeEntityFlags() {
        Instant time = Instant.parse("2026-12-16T10:15:30Z");
        List<Object> payloads = List.of(
                new TenantResponse(1L, "Acme", "acme", "FREE", time, time),
                new PromptConfigResponse(1L, "calm", "English", "{tone}", null, true),
                new ChatResponse("Hello", 1, 10, false),
                new KnowledgeEntryResponse(1L, 1L, "Hours", "9 to 6", "general", 0, 5, time, time));

        for (Object payload : payloads) {
            String json = jsonMapper.writeValueAsString(ApiResponse.success("ok", payload));
            assertThat(json).doesNotContain("\"active\"", "\"deleted\"", "isActive", "isDeleted");
        }
    }

    @Test
    void writesIsoTimestampsAndOmitsUnusedFields() {
        Instant time = Instant.parse("2026-12-16T10:15:30Z");

        String json = jsonMapper.writeValueAsString(
                ApiResponse.success("ok", new TenantResponse(1L, "Acme", "acme", "FREE", time, time)));

        assertThat(json)
                .contains("\"createdOn\":\"2026-12-16T10:15:30Z\"")
                .doesNotContain("errorCode", "metadata", "errors", "path");
    }
}
