package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.KnowledgeEntryRequest;
import com.ayushstwt.supportdesk.dto.KnowledgeEntryResponse;
import com.ayushstwt.supportdesk.dto.KnowledgePreviewResponse;
import com.ayushstwt.supportdesk.dto.PageMetadata;
import com.ayushstwt.supportdesk.service.KnowledgeService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @Operation(summary = "Add a knowledge entry")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.VALIDATION_FAILED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TITLE_EXISTS)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.KNOWLEDGE_LIMIT)))
    @PostMapping
    public ResponseEntity<ApiResponse<KnowledgeEntryResponse>> create(@PathVariable Long tenantId,
            @Valid @RequestBody KnowledgeEntryRequest request) {
        KnowledgeEntryResponse created = knowledgeService.create(tenantId, request);
        return ResponseEntity.created(URI.create("/api/v1/tenants/" + tenantId + "/knowledge/" + created.id()))
                .body(ApiResponse.success("Knowledge entry created successfully", created));
    }

    @Operation(summary = "List knowledge entries, highest priority first")
    @GetMapping
    public ResponseEntity<ApiResponse<List<KnowledgeEntryResponse>>> list(@PathVariable Long tenantId,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        Sort sort = Sort.by(Sort.Order.desc("priority"), Sort.Order.desc("updatedOn"), Sort.Order.desc("id"));
        Page<KnowledgeEntryResponse> result =
                knowledgeService.list(tenantId, category, PageRequest.of(page, size, sort));
        return ResponseEntity.ok(ApiResponse.success("Knowledge entries retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Show the knowledge that would be placed into the prompt")
    @GetMapping("/preview")
    public ResponseEntity<ApiResponse<KnowledgePreviewResponse>> preview(@PathVariable Long tenantId) {
        return ResponseEntity.ok(ApiResponse.success("Knowledge preview generated successfully",
                knowledgeService.preview(tenantId)));
    }

    @Operation(summary = "Get a knowledge entry")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ENTRY_NOT_FOUND)))
    @GetMapping("/{entryId}")
    public ResponseEntity<ApiResponse<KnowledgeEntryResponse>> get(@PathVariable Long tenantId,
            @PathVariable Long entryId) {
        return ResponseEntity.ok(ApiResponse.success("Knowledge entry retrieved successfully",
                knowledgeService.get(tenantId, entryId)));
    }

    @Operation(summary = "Replace a knowledge entry")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ENTRY_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TITLE_EXISTS)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.KNOWLEDGE_LIMIT)))
    @PutMapping("/{entryId}")
    public ResponseEntity<ApiResponse<KnowledgeEntryResponse>> update(@PathVariable Long tenantId,
            @PathVariable Long entryId, @Valid @RequestBody KnowledgeEntryRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Knowledge entry updated successfully",
                knowledgeService.update(tenantId, entryId, request)));
    }

    @Operation(summary = "Delete a knowledge entry")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ENTRY_NOT_FOUND)))
    @DeleteMapping("/{entryId}")
    public ResponseEntity<Void> delete(@PathVariable Long tenantId, @PathVariable Long entryId) {
        knowledgeService.delete(tenantId, entryId);
        return ResponseEntity.noContent().build();
    }
}
