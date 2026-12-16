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

    public static final String SESSION_NOT_FOUND = """
            {"status":"error","message":"Chat session with id 3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d not found","errorCode":"E002","data":null,
             "path":"/api/v1/tenants/1/sessions/3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d",
             "timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String SESSION_CLOSED = """
            {"status":"error","message":"Chat session is closed","errorCode":"E011","data":null,
             "path":"/api/v1/tenants/1/sessions/3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d/messages",
             "timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String SESSION_EXPIRED = """
            {"status":"error","message":"Chat session has expired","errorCode":"E003","data":null,
             "path":"/api/v1/tenants/1/sessions/3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d/messages",
             "timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String SESSION_BUSY = """
            {"status":"error","message":"Another message is being processed for this session","errorCode":"E012","data":null,
             "path":"/api/v1/tenants/1/sessions/3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d/messages",
             "timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String MESSAGE_BLOCKED = """
            {"status":"error","message":"Message blocked by guardrails","errorCode":"E007","data":null,
             "path":"/api/v1/tenants/1/chat","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String USAGE_LIMIT = """
            {"status":"error","message":"Usage limit reached for this plan","errorCode":"E006","data":null,
             "path":"/api/v1/tenants/1/chat","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String UNAUTHORIZED = """
            {"status":"error","message":"Authentication required or API key invalid","errorCode":"E013","data":null,
             "path":"/api/v1/tenants/1","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String FORBIDDEN = """
            {"status":"error","message":"Not allowed to access this tenant","errorCode":"E014","data":null,
             "path":"/api/v1/tenants/2","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String OWN_API_KEY = """
            {"status":"error","message":"An API key cannot revoke itself","errorCode":"E015","data":null,
             "path":"/api/v1/tenants/1/api-keys/1","timestamp":"2026-12-16T10:15:30Z"}""";

    public static final String API_KEY_NOT_FOUND = """
            {"status":"error","message":"API key with id 9 not found","errorCode":"E016","data":null,
             "path":"/api/v1/tenants/1/api-keys/9","timestamp":"2026-12-16T10:15:30Z"}""";

    private OpenApiExamples() {
    }
}
