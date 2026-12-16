package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.PromptConfigRequest;
import com.ayushstwt.supportdesk.dto.PromptConfigResponse;
import com.ayushstwt.supportdesk.service.PromptConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Prompt configuration")
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/prompt-config")
@RequiredArgsConstructor
public class PromptConfigController {

    private final PromptConfigService promptConfigService;

    @Operation(summary = "Create or replace a tenant's prompt configuration")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.VALIDATION_FAILED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @PutMapping
    public ResponseEntity<ApiResponse<PromptConfigResponse>> save(@PathVariable Long tenantId,
            @Valid @RequestBody PromptConfigRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Prompt configuration saved successfully",
                promptConfigService.save(tenantId, request)));
    }

    @Operation(summary = "Get a tenant's prompt configuration")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @GetMapping
    public ResponseEntity<ApiResponse<PromptConfigResponse>> get(@PathVariable Long tenantId) {
        return ResponseEntity.ok(ApiResponse.success("Prompt configuration retrieved successfully",
                promptConfigService.get(tenantId)));
    }
}
