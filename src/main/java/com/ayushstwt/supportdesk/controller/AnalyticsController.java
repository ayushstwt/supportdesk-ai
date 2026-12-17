package com.ayushstwt.supportdesk.controller;

import com.ayushstwt.supportdesk.config.OpenApiExamples;
import com.ayushstwt.supportdesk.dto.AnalyticsDailyResponse;
import com.ayushstwt.supportdesk.dto.AnalyticsSummaryResponse;
import com.ayushstwt.supportdesk.dto.ApiResponse;
import com.ayushstwt.supportdesk.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Analytics")
@RestController
@RequestMapping(path = "/api/v1/tenants/{tenantId}/analytics", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class AnalyticsController {

    private static final String DATE = "uuuu-MM-dd";
    private static final String FROM = "First UTC day, included. Default: six days before the last day";
    private static final String TO = "Last UTC day, included. Default: today";

    private final AnalyticsService analyticsService;

    @Operation(summary = "Totals for a range of days")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(OpenApiExamples.ANALYTICS_SUMMARY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ANALYTICS_RANGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AnalyticsSummaryResponse>> summary(@PathVariable Long tenantId,
            @Parameter(description = FROM, example = "2026-12-10")
            @RequestParam(required = false) @DateTimeFormat(pattern = DATE) LocalDate from,
            @Parameter(description = TO, example = "2026-12-16")
            @RequestParam(required = false) @DateTimeFormat(pattern = DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.success("Analytics summary retrieved successfully",
                analyticsService.summary(tenantId, from, to)));
    }

    @Operation(summary = "One entry per day, including days without activity")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(OpenApiExamples.ANALYTICS_DAILY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.ANALYTICS_RANGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(OpenApiExamples.TENANT_NOT_FOUND)))
    @GetMapping("/daily")
    public ResponseEntity<ApiResponse<List<AnalyticsDailyResponse>>> daily(@PathVariable Long tenantId,
            @Parameter(description = FROM, example = "2026-12-15")
            @RequestParam(required = false) @DateTimeFormat(pattern = DATE) LocalDate from,
            @Parameter(description = TO, example = "2026-12-16")
            @RequestParam(required = false) @DateTimeFormat(pattern = DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.success("Daily analytics retrieved successfully",
                analyticsService.daily(tenantId, from, to)));
    }
}
