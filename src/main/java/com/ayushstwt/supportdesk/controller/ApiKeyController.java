package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiKeyCreateRequest;
import com.ayushstwt.supportdesk.dto.ApiKeyCreatedResponse;
import com.ayushstwt.supportdesk.dto.ApiKeyResponse;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.PageMetadata;
import com.ayushstwt.supportdesk.security.ApiPrincipal;
import com.ayushstwt.supportdesk.service.ApiKeyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "API keys")
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    @Operation(summary = "Create an API key; the key is shown only in this response")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<ApiResponse<ApiKeyCreatedResponse>> create(@PathVariable Long tenantId,
            @Valid @RequestBody ApiKeyCreateRequest request) {
        ApiKeyCreatedResponse created = apiKeyService.create(tenantId, request.label(), request.expiresAt());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("API key created successfully", created));
    }

    @Operation(summary = "List API keys, without their secrets")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<ApiResponse<List<ApiKeyResponse>>> list(@PathVariable Long tenantId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        Page<ApiKeyResponse> result = apiKeyService.list(tenantId, PageRequest.of(page, size, Sort.by("id")));
        return ResponseEntity.ok(ApiResponse.success("API keys retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Revoke an API key")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.API_KEY_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.OWN_API_KEY)))
    @DeleteMapping("/{keyId}")
    public ResponseEntity<ApiResponse<Void>> revoke(@PathVariable Long tenantId, @PathVariable Long keyId,
            @Parameter(hidden = true) @AuthenticationPrincipal ApiPrincipal caller) {
        apiKeyService.revoke(tenantId, keyId, caller);
        return ResponseEntity.ok(ApiResponse.success("API key revoked successfully", null));
    }
}
