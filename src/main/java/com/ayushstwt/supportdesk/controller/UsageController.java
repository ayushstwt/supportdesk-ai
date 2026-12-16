package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.UsageTodayResponse;
import com.ayushstwt.supportdesk.service.UsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usage")
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/usage")
@RequiredArgsConstructor
public class UsageController {

    private final UsageService usageService;

    @Operation(summary = "Today's token usage (UTC day)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @GetMapping("/today")
    public ResponseEntity<ApiResponse<UsageTodayResponse>> today(@PathVariable Long tenantId) {
        return ResponseEntity.ok(ApiResponse.success("Usage retrieved successfully", usageService.today(tenantId)));
    }
}
