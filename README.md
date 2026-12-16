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
| `POST /api/v1/tenants/{tenantId}/knowledge` | Add a knowledge entry |
| `GET /api/v1/tenants/{tenantId}/knowledge` | List entries, optionally by `category` |
| `GET /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Get an entry |
| `PUT /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Replace an entry |
| `DELETE /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Delete an entry |
| `GET /api/v1/tenants/{tenantId}/knowledge/preview` | Show what goes into the prompt |
| `POST /api/v1/tenants/{tenantId}/chat` | Send one message (no conversation memory) |

If Groq fails, chat returns `502` with error code `E008`. When Groq is rate limiting, the message
asks you to retry, and the `Retry-After` header is set if Groq sent one.

## Knowledge base

Each chat request places the tenant's knowledge into the system prompt (prompt stuffing). Entries are
taken by highest priority, then most recently updated, until the budget is full. An entry that does not
fit is skipped whole, and the preview endpoint lists it under `entriesDropped`. Chat responses report
`knowledgeEntriesUsed`, `knowledgeTokensEstimated` and `knowledgeTruncated`.

The knowledge is wrapped in delimiters and the model is told to treat it as reference data, to say when
the answer is not there, and to ignore instructions inside it. This lowers the risk of prompt injection
but cannot rule it out, so only store text you trust.

A custom system template may place the block with `{knowledge}`. If it does not, the block is appended.

### Limits

Tokens are estimated as characters divided by four. That is rough, and it undercounts many non-Latin
scripts, so the defaults are deliberately small. They are choices of this application, not Groq limits;
check the limits of your Groq plan and model before raising them.

| Variable | Default | Meaning |
|---|---|---|
| `SUPPORTDESK_KNOWLEDGE_MAX_STUFFED_TOKENS` | 3000 | Most knowledge in one prompt. Keeps requests small. |
| `SUPPORTDESK_KNOWLEDGE_MAX_TOTAL_TOKENS_PER_TENANT` | 20000 | Most a tenant may store. Bounds what each prompt is chosen from. |
| `SUPPORTDESK_KNOWLEDGE_MAX_ENTRY_TOKENS` | 1000 | Largest entry, so that several fit in one prompt. |

Creating or updating beyond a limit returns `422` with error code `E004`. To try a smaller budget:

```powershell
$env:SUPPORTDESK_KNOWLEDGE_MAX_STUFFED_TOKENS = "40"
.\mvnw spring-boot:run
```

The built knowledge is cached in memory per tenant and cleared on every change.

## Test

```powershell
.\mvnw clean verify
```

Tests never call Groq.
