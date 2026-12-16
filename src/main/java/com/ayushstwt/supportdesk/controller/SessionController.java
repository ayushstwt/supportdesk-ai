package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.dto.ChatRequest;
import com.ayushstwt.supportdesk.dto.ChatResponse;
import com.ayushstwt.supportdesk.dto.PageMetadata;
import com.ayushstwt.supportdesk.dto.SessionCreateRequest;
import com.ayushstwt.supportdesk.dto.SessionMessageResponse;
import com.ayushstwt.supportdesk.dto.SessionResponse;
import com.ayushstwt.supportdesk.entity.SessionStatus;
import com.ayushstwt.supportdesk.service.ChatSessionService;
import com.ayushstwt.supportdesk.service.SessionChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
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

@Tag(name = "Chat sessions")
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final ChatSessionService sessionService;
    private final SessionChatService sessionChatService;

    @Operation(summary = "Start a chat session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @PostMapping
    public ResponseEntity<ApiResponse<SessionResponse>> create(@PathVariable Long tenantId,
            @Valid @RequestBody SessionCreateRequest request) {
        SessionResponse created = sessionService.create(tenantId, request.customerRef());
        return ResponseEntity
                .created(URI.create("/api/v1/tenants/" + tenantId + "/sessions/" + created.sessionId()))
                .body(ApiResponse.success("Session created successfully", created));
    }

    @Operation(summary = "List sessions, most recently active first")
    @GetMapping
    public ResponseEntity<ApiResponse<List<SessionResponse>>> list(@PathVariable Long tenantId,
            @RequestParam(required = false) SessionStatus status,
            @RequestParam(required = false) String customerRef,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        Sort sort = Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("id"));
        Page<SessionResponse> result =
                sessionService.list(tenantId, status, customerRef, PageRequest.of(page, size, sort));
        return ResponseEntity.ok(ApiResponse.success("Sessions retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Get a session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_NOT_FOUND)))
    @GetMapping("/{sessionId}")
    public ResponseEntity<ApiResponse<SessionResponse>> get(@PathVariable Long tenantId,
            @PathVariable UUID sessionId) {
        return ResponseEntity.ok(ApiResponse.success("Session retrieved successfully",
                sessionService.get(tenantId, sessionId)));
    }

    @Operation(summary = "Send a message in a session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = {
                    @ExampleObject(name = "closed", value = OpenApiExamples.SESSION_CLOSED),
                    @ExampleObject(name = "busy", value = OpenApiExamples.SESSION_BUSY)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "410", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_EXPIRED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.AI_UNAVAILABLE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.MESSAGE_BLOCKED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.USAGE_LIMIT)))
    @PostMapping("/{sessionId}/messages")
    public ResponseEntity<ApiResponse<ChatResponse>> send(@PathVariable Long tenantId,
            @PathVariable UUID sessionId, @Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Reply generated successfully",
                sessionChatService.send(tenantId, sessionId, request.message())));
    }

    @Operation(summary = "Get the message history, oldest first")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_NOT_FOUND)))
    @GetMapping("/{sessionId}/messages")
    public ResponseEntity<ApiResponse<List<SessionMessageResponse>>> history(@PathVariable Long tenantId,
            @PathVariable UUID sessionId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<SessionMessageResponse> result =
                sessionService.history(tenantId, sessionId, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Messages retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Close a session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_CLOSED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "410", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.SESSION_EXPIRED)))
    @PostMapping("/{sessionId}/close")
    public ResponseEntity<ApiResponse<SessionResponse>> close(@PathVariable Long tenantId,
            @PathVariable UUID sessionId) {
        return ResponseEntity.ok(ApiResponse.success("Session closed successfully",
                sessionService.close(tenantId, sessionId)));
    }
}
