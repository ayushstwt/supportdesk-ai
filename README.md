# SupportDesk AI

Backend for tenant-specific customer support chat. Java 21, Spring Boot, Spring AI and Postgres.
Chat replies come from a model hosted on [Groq](https://console.groq.com), called through its
OpenAI-compatible API.

## Requirements

- JDK 21
- Docker, for Postgres and the integration tests
- A Groq API key, for real chat replies

## Run (PowerShell)

```powershell
$env:GROQ_API_KEY = "<your key>"
$env:GROQ_MODEL = "openai/gpt-oss-120b"
.\mvnw spring-boot:run
```

Spring Boot starts Postgres from `compose.yaml`. Swagger UI is at http://localhost:8080/swagger-ui.html.

The application also starts without these variables; only the chat endpoint fails (E008).
It does not read `.env` files, so set the variables in your shell or IDE.

| Variable | Purpose | Default |
|---|---|---|
| `GROQ_API_KEY` | Groq API key | none |
| `GROQ_MODEL` | Model ID, see [Groq models](https://console.groq.com/docs/models) | none |
| `GROQ_BASE_URL` | API base URL, including `/v1` | `https://api.groq.com/openai/v1` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Used when running without Docker Compose support | local values |

## API

| Method and path | Purpose |
|---|---|
| `POST /api/v1/tenants` | Create a tenant |
| `GET /api/v1/tenants` | List tenants |
| `GET /api/v1/tenants/{tenantId}` | Get a tenant |
| `PUT /api/v1/tenants/{tenantId}/prompt-config` | Save the prompt configuration |
| `GET /api/v1/tenants/{tenantId}/prompt-config` | Get the prompt configuration |
| `POST /api/v1/tenants/{tenantId}/chat` | Send one message (no conversation memory) |

If Groq fails, chat returns `502` with error code `E008`. When Groq is rate limiting, the message
asks you to retry, and the `Retry-After` header is set if Groq sent one.

## Test

```powershell
.\mvnw clean verify
```

Tests never call Groq.
