package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.PageMetadata;
import com.ayushstwt.supportdesk.dto.TenantCreateRequest;
import com.ayushstwt.supportdesk.dto.TenantCreatedResponse;
import com.ayushstwt.supportdesk.dto.TenantResponse;
import com.ayushstwt.supportdesk.service.TenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tenants")
@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @Operation(summary = "Create a tenant (admin only); the response shows its first API key once")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.VALIDATION_FAILED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ALREADY_EXISTS)))
    @PostMapping
    public ResponseEntity<ApiResponse<TenantCreatedResponse>> create(@Valid @RequestBody TenantCreateRequest request) {
        TenantCreatedResponse created = tenantService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/tenants/" + created.id()))
                .body(ApiResponse.success("Tenant created successfully", created));
    }

    @Operation(summary = "Get a tenant")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @GetMapping("/{tenantId}")
    public ResponseEntity<ApiResponse<TenantResponse>> get(@PathVariable Long tenantId) {
        return ResponseEntity.ok(ApiResponse.success("Tenant retrieved successfully", tenantService.get(tenantId)));
    }

    @Operation(summary = "List tenants")
    @GetMapping
    public ResponseEntity<ApiResponse<List<TenantResponse>>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        Page<TenantResponse> result = tenantService.list(PageRequest.of(page, size, Sort.by("id")));
        return ResponseEntity.ok(ApiResponse.success("Tenants retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }
}
