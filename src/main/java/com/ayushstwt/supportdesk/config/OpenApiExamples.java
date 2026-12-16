package com.ayushstwt.supportdesk.config;

/** Error response examples shared by the controllers' API documentation. */
public final class OpenApiExamples {

    public static final String VALIDATION_FAILED = """
            {"status":"error","message":"Validation failed","errorCode":"E005","data":null,
             "errors":[{"field":"name","message":"must not be blank"}],
             "path":"/api/v1/tenants","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String TENANT_NOT_FOUND = """
            {"status":"error","message":"Tenant with id 42 not found","errorCode":"E001","data":null,
             "path":"/api/v1/tenants/42","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String ALREADY_EXISTS = """
            {"status":"error","message":"Tenant with slug acme-stores already exists","errorCode":"E009","data":null,
             "path":"/api/v1/tenants","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String AI_UNAVAILABLE = """
            {"status":"error","message":"AI provider is unavailable","errorCode":"E008","data":null,
             "path":"/api/v1/tenants/1/chat","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String TITLE_EXISTS = """
            {"status":"error","message":"Knowledge entry with title Opening hours already exists","errorCode":"E009",
             "data":null,"path":"/api/v1/tenants/1/knowledge","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String KNOWLEDGE_LIMIT = """
            {"status":"error","message":"Knowledge exceeds the per-entry limit of 1000 tokens","errorCode":"E004",
             "data":null,"path":"/api/v1/tenants/1/knowledge","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String ENTRY_NOT_FOUND = """
            {"status":"error","message":"Knowledge entry with id 42 not found","errorCode":"E010","data":null,
             "path":"/api/v1/tenants/1/knowledge/42","timestamp":"2026-12-16T10:15:30Z"}""";

    private OpenApiExamples() {
    }
}
