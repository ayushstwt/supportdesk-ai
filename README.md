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

# Required: at least 32 characters. Keep it somewhere safe
$bytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
$env:SUPPORTDESK_ADMIN_API_KEY = [Convert]::ToBase64String($bytes)

.\mvnw spring-boot:run
```

Spring Boot starts Postgres from `compose.yaml`. Swagger UI is at http://localhost:8080/swagger-ui.html.

The application does not start without `SUPPORTDESK_ADMIN_API_KEY`. It does start without the Groq
variables; then only the chat endpoints fail (E008).
It does not read `.env` files, so set the variables in your shell or IDE.

| Variable | Purpose | Default |
|---|---|---|
| `SUPPORTDESK_ADMIN_API_KEY` | Admin key, at least 32 characters (required) | none |
| `SUPPORTDESK_DOCS_PUBLIC` | Swagger UI and `/v3/api-docs` without a key | `true` |
| `SUPPORTDESK_CORS_ALLOWED_ORIGINS` | Browser origins that may call the API, comma separated | none |
| `GROQ_API_KEY` | Groq API key | none |
| `GROQ_MODEL` | Model ID, see [Groq models](https://console.groq.com/docs/models) | none |
| `GROQ_BASE_URL` | API base URL, including `/v1` | `https://api.groq.com/openai/v1` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Used when running without Docker Compose support | local values |

## Run with Docker

`compose.full.yaml` runs the application and its own Postgres. It needs only Docker, and does not touch the
database that `compose.yaml` starts for development.

1. Create the settings file. Git ignores `.env`.

   ```powershell
   Copy-Item .env.example .env
   ```

2. Generate two secrets, one for `SUPPORTDESK_ADMIN_API_KEY` and one for `POSTGRES_PASSWORD`:

   ```powershell
   1..2 | ForEach-Object {
     $bytes = [byte[]]::new(32)
     [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
     [Convert]::ToBase64String($bytes)
   }
   ```

   Put them in `.env` together with your `GROQ_API_KEY`:

   ```powershell
   notepad .env
   ```

3. Build and start:

   ```powershell
   docker compose -f compose.full.yaml up --build --detach
   docker compose -f compose.full.yaml ps
   docker compose -f compose.full.yaml logs app
   ```

   The application is ready when `ps` shows it as `healthy`. A missing required variable is named before
   anything starts. An admin key that is too short is reported in the log, and the container keeps
   restarting until it is fixed.

4. Create the first tenant. Its key is shown only once:

   ```powershell
   $adminKey = (Select-String -Path .env -Pattern '^SUPPORTDESK_ADMIN_API_KEY=(.+)$').Matches[0].Groups[1].Value
   $created = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/tenants" `
     -Headers @{ "X-Admin-Key" = $adminKey } -ContentType "application/json" `
     -Body '{"name":"Acme","slug":"acme","plan":"FREE"}'
   $created.data.apiKey.key
   ```

5. Chat with the tenant key:

   ```powershell
   $headers = @{ "X-API-Key" = $created.data.apiKey.key }
   $chat = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/tenants/$($created.data.id)/chat" `
     -Headers $headers -ContentType "application/json" -Body '{"message":"What can you help me with?"}'
   $chat.data.reply
   ```

Stop, keeping the data:

```powershell
docker compose -f compose.full.yaml down
```

Stop and **delete the database**:

```powershell
docker compose -f compose.full.yaml down --volumes
```

| Variable | Default | Meaning |
|---|---|---|
| `POSTGRES_PASSWORD` | none, required | Database password |
| `POSTGRES_DB`, `POSTGRES_USER` | `supportdesk` | Database name and user |
| `APP_PORT` | `8080` | Port on your machine |
| `APP_MEMORY_LIMIT` | `1g` | Memory limit of the application container |
| `APP_JAVA_OPTIONS` | `-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError` | JVM options; the heap is a share of the limit |

The other variables in this README work here too, with the same defaults, except that
`SUPPORTDESK_DOCS_PUBLIC` is `false`. Leave out what you do not need: an empty value can stop the application.
The three `POSTGRES_` variables are fixed when the volume is created. Changing them in `.env` later does not
change the database, and the application can then no longer connect.

### Production notes

- Run it behind HTTPS. The container serves plain HTTP, and the keys travel in headers.
- Keep the database port closed. `compose.full.yaml` does not publish it.
- Rotate the admin key, the tenant keys and the Groq key, see [Rotating keys](#rotating-keys).
- Back up the database volume regularly, and test restoring it.
- Never put a tenant key in public website or mobile app code.
- Anyone who can use Docker on the server can read the secrets from the running container.

## API

| Method and path | Purpose |
|---|---|
| `POST /api/v1/tenants` | Create a tenant and its first API key (admin) |
| `GET /api/v1/tenants` | List tenants (admin) |
| `GET /api/v1/tenants/{tenantId}` | Get a tenant |
| `POST /api/v1/tenants/{tenantId}/api-keys` | Create an API key (admin) |
| `GET /api/v1/tenants/{tenantId}/api-keys` | List API keys, without their secrets (admin) |
| `DELETE /api/v1/tenants/{tenantId}/api-keys/{keyId}` | Revoke an API key (admin) |
| `PUT /api/v1/tenants/{tenantId}/prompt-config` | Save the prompt configuration |
| `GET /api/v1/tenants/{tenantId}/prompt-config` | Get the prompt configuration |
| `POST /api/v1/tenants/{tenantId}/knowledge` | Add a knowledge entry |
| `GET /api/v1/tenants/{tenantId}/knowledge` | List entries, optionally by `category` |
| `GET /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Get an entry |
| `PUT /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Replace an entry |
| `DELETE /api/v1/tenants/{tenantId}/knowledge/{entryId}` | Delete an entry |
| `GET /api/v1/tenants/{tenantId}/knowledge/preview` | Show what goes into the prompt |
| `POST /api/v1/tenants/{tenantId}/chat` | Send one message (no conversation memory) |
| `POST /api/v1/tenants/{tenantId}/sessions` | Start a chat session |
| `GET /api/v1/tenants/{tenantId}/sessions` | List sessions, optionally by `status` and `customerRef` |
| `GET /api/v1/tenants/{tenantId}/sessions/{sessionId}` | Get a session |
| `POST /api/v1/tenants/{tenantId}/sessions/{sessionId}/messages` | Send a message with conversation memory |
| `POST /api/v1/tenants/{tenantId}/sessions/{sessionId}/messages/stream` | The same, with the reply as a stream |
| `GET /api/v1/tenants/{tenantId}/sessions/{sessionId}/messages` | Message history, oldest first |
| `POST /api/v1/tenants/{tenantId}/sessions/{sessionId}/close` | Close a session |
| `GET /api/v1/tenants/{tenantId}/usage/today` | Tokens used today, limit and remaining |
| `GET /api/v1/tenants/{tenantId}/analytics/summary` | Totals for a range of days |
| `GET /api/v1/tenants/{tenantId}/analytics/daily` | One entry per day |

A chat `message` may be at most 4000 characters, on every chat endpoint.

Every endpoint needs a key, see [Access control](#access-control).

If Groq fails, chat returns `502` with error code `E008`. When Groq is rate limiting, the message
asks you to retry, and the `Retry-After` header is set if Groq sent one.

## Access control

| Who | Header | May call |
|---|---|---|
| Operator | `X-Admin-Key` | Everything, including creating and listing tenants and managing API keys |
| Tenant | `X-API-Key` | Everything under `/api/v1/tenants/{its own id}` except `/api-keys` |

`GET /actuator/health` is public, and so is the API documentation unless `SUPPORTDESK_DOCS_PUBLIC` is
`false`. Everything else is refused. In Swagger UI, use the Authorize button.

A missing, wrong, revoked or expired key gets `401` `E013`, always with the same body. A valid key on
another tenant's path gets `403` `E014`, whether or not that tenant exists. So does a tenant key on any
`/api-keys` path, including its own tenant's.

### Tenant keys

A key looks like `sd_<8 characters>_<secret>`. It is shown once, in the response that creates it. Only its
SHA-256 hash is stored, so a lost key cannot be recovered: create a new one. A tenant can have several
keys, each with a label and an optional expiry. `lastUsedAt` is accurate to about a minute.

Tenants created before keys existed have none. The admin creates their first one:

```powershell
$headers = @{ "X-Admin-Key" = $env:SUPPORTDESK_ADMIN_API_KEY }
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/tenants/1/api-keys" `
  -Headers $headers -ContentType "application/json" -Body '{"label":"backend"}'
```

### Rotating keys

Tenant key: rotation is done by the platform admin, because only the admin key can create, list and revoke
keys. The admin creates a new key, the tenant moves its application to it, and the admin checks in the
list that the old key is no longer used, then revokes it:

```powershell
$headers = @{ "X-Admin-Key" = $env:SUPPORTDESK_ADMIN_API_KEY }
$keys = "http://localhost:8080/api/v1/tenants/1/api-keys"
Invoke-RestMethod -Uri $keys -Headers $headers
Invoke-RestMethod -Method Delete -Uri "$keys/<old key id>" -Headers $headers
```

After a leak, the admin revokes the leaked key at once and creates a new one. A leaked tenant key cannot
create or revoke keys, but until it is revoked it can do everything else its tenant can.

Admin key: set a new `SUPPORTDESK_ADMIN_API_KEY` and restart. There is only one, so the old one stops
working at once.

### Known limits

- Failed authentication attempts are not throttled yet.
- A tenant key gives full access to the tenant. **Never put it in public website or mobile app code.**
  A restricted public widget token is planned.
- Keys travel in headers, so use HTTPS outside your own machine.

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

## Chat sessions

A session keeps its conversation in Postgres, so it survives restarts. `sessionId` is a UUID. The model
receives the current system prompt and knowledge, the last messages of the session, and the new message.
The system prompt and knowledge are rebuilt on every turn and never stored.
Only the visible text of a reply is stored. A reasoning model's reasoning is discarded, because it can
quote the prompt and knowledge, and Groq rejects a request that sends it back.

| Status | Meaning | A new message returns |
|---|---|---|
| `ACTIVE` | Usable | a reply |
| `CLOSED` | Closed through the API | `409` `E011` |
| `EXPIRED` | Idle longer than the timeout | `410` `E003` |

Closed and expired sessions and their history stay readable until the retention period has passed.
After that a background sweep deletes their messages. The session record itself is kept.

**One message at a time.** A request takes a lease on its session before calling the model. A second
message that arrives meanwhile gets `409` `E012`; retry it after the first one finishes. The lease
expires, so a crashed request cannot block a session. It works across several application instances.
If the model call fails or returns nothing, the message is removed from the history, so it can be sent
again. If the application stops during a call, that message stays without a reply.

| Variable | Default | Meaning |
|---|---|---|
| `SUPPORTDESK_SESSION_IDLE_TIMEOUT` | `30m` | Inactivity before a session expires |
| `SUPPORTDESK_SESSION_MEMORY_WINDOW_MESSAGES` | `10` | Earlier messages sent to the model (whole turns) |
| `SUPPORTDESK_SESSION_SWEEP_INTERVAL` | `5m` | Pause between background sweeps |
| `SUPPORTDESK_SESSION_MEMORY_RETENTION` | `30d` | How long messages are kept after a session ends |
| `SUPPORTDESK_SESSION_MESSAGE_LEASE` | `2m` | Longest time one message may hold a session |

Keep the lease longer than the model call can take, including retries. The window limits the number of
messages, not tokens, so long conversations make larger requests.

### Streaming replies

`POST /api/v1/tenants/{tenantId}/sessions/{sessionId}/messages/stream` takes the same body as `/messages`
and answers with server-sent events (`text/event-stream`) while the model is writing.

| Event | Data | When |
|---|---|---|
| `token` | `{"text"}` | The next piece of the reply, many times |
| `done` | `{"knowledgeEntriesUsed", "knowledgeTokensEstimated", "knowledgeTruncated", "promptTokens", "completionTokens", "tokensEstimated"}` | Once, when the reply is complete and stored |
| `error` | `{"errorCode", "message"}` | Once, instead of `done` |

```text
event:token
data: {"text":"We are "}

event:token
data: {"text":"open until 6pm."}

event:done
data: {"knowledgeEntriesUsed":1,"knowledgeTokensEstimated":12,"knowledgeTruncated":false,"promptTokens":245,"completionTokens":46,"tokensEstimated":false}
```

The stream closes after `done` or `error`. If it closes without either, the connection was lost. Lines that
start with a colon are comments that keep the connection open; ignore them. `tokensEstimated` is `true`
when the provider sent no token counts.

A message that is refused before the model is called gets the usual JSON error and status instead of a
stream, for example `400` `E007`, `409` `E012` or `429` `E006`. From then on the status is `200`, and
failures arrive as an `error` event:

| Code | Meaning |
|---|---|
| `E008` | The provider failed, or the reply broke off |
| `E017` | The reply took longer than the maximum duration |

PowerShell. `-N` makes curl show each event at once:

```powershell
$url = "http://localhost:8080/api/v1/tenants/1/sessions/<session id>/messages/stream"
'{"message":"What are your opening hours?"}' |
  curl.exe -N -X POST $url -H "X-API-Key: <tenant key>" -H "Content-Type: application/json" --data-binary "@-"
```

JavaScript. `EventSource` does not work here, because it cannot send the key header or a body. Run this on
your server, since the key must not reach a browser:

```javascript
const response = await fetch(url, {
  method: "POST",
  headers: { "X-API-Key": tenantKey, "Content-Type": "application/json" },
  body: JSON.stringify({ message: "What are your opening hours?" }),
});
if (!response.ok) {
  throw new Error((await response.json()).errorCode);
}

const decoder = new TextDecoder();
let buffer = "";
for await (const chunk of response.body) {
  buffer += decoder.decode(chunk, { stream: true });
  const blocks = buffer.split("\n\n");
  buffer = blocks.pop(); // May be incomplete
  for (const block of blocks) {
    const event = block.match(/^event:(.*)$/m)?.[1];
    const data = block.match(/^data:(.*)$/m)?.[1];
    if (!event) continue; // A comment
    const body = JSON.parse(data);
    if (event === "token") process.stdout.write(body.text);
    if (event === "error") throw new Error(body.errorCode);
  }
}
```

**When a reply is not completed.** If the provider fails, the time runs out or the client disconnects, the
partial reply is discarded together with its question, so the history never holds half a turn. Send the
message again. The tokens used until then still count. If the model had already finished, the turn is kept,
even if the client did not receive `done`; the message history shows it.

**Proxies.** A proxy that buffers responses holds the events back. The response carries
`X-Accel-Buffering: no`, which nginx honours; switch buffering off yourself in others. Do not compress
`text/event-stream`, and keep the proxy's read timeout longer than the keep-alive interval.

| Variable | Default | Meaning |
|---|---|---|
| `SUPPORTDESK_STREAM_MAX_DURATION` | `90s` | Longest time for one reply. Must be shorter than the message lease, or the application does not start |
| `SUPPORTDESK_STREAM_KEEP_ALIVE_INTERVAL` | `10s` | Pause between keep-alive comments |

Known limits:

- A disconnect is noticed only when something is written, so it can take until the next token or two
  keep-alive comments. Until then the session is busy (`E012`).
- A stream cannot be resumed.
- A restart gives running replies 30 seconds to finish, then cuts them off.
- Token counts of a cancelled reply are estimates and leave out reasoning tokens.
- Personal data is masked in the question, not in the reply.

### Upgrading Spring AI

Keep the Spring AI version pinned. The `ai_session`, `ai_session_index` and `ai_session_event` tables are
created by `V3__chat_session.sql` and read directly by the application. Before upgrading, compare them
with `org/springframework/ai/session/jdbc/schema-postgresql.sql` in the new `spring-ai-session-jdbc` jar,
and add a new migration for any difference.

## Safety, limits and audit

All chat endpoints run the same checks before the model is called: guardrail, then personal data
masking, then the usage limit.

### Guardrail

A message that matches a block pattern is rejected with `400` `E007`. Nothing is sent to the model or
saved in the conversation. The log names the rule, not the message. The default rules cover requests to
ignore instructions or reveal the prompt, attempts to change the assistant's role, and fake knowledge
delimiters. Patterns are easy to work around and can block innocent text, so treat them as one layer.
The rules are `supportdesk.guardrail.block-patterns` in `application.yml`, each with a name and a pattern.
Setting that list elsewhere replaces all of the defaults.

### Personal data masking

Email addresses, Indian mobile numbers, payment cards (Luhn checked), Aadhaar numbers (checksum
checked) and PANs are replaced by `[EMAIL]`, `[PHONE]`, `[CARD]`, `[AADHAAR]` and `[PAN]` before the
model or the conversation history sees them. Each type has a switch, such as `SUPPORTDESK_PII_PHONE`.

Limits: the assistant cannot repeat a masked value back. A 10 digit number starting with 6 to 9 is taken
for a phone number, even if it is an order number. Some long reference numbers pass a checksum by
chance. Names and addresses are not detected, nor are other countries' phone formats. Text stored before
masking was enabled is not changed. The system prompt and knowledge are not masked.

### Usage limits

| Plan | Variable | Default tokens per UTC day |
|---|---|---|
| `FREE` | `SUPPORTDESK_USAGE_FREE_DAILY_TOKEN_LIMIT` | 20000 |
| `PRO` | `SUPPORTDESK_USAGE_PRO_DAILY_TOKEN_LIMIT` | 100000 |
| `ENTERPRISE` | `SUPPORTDESK_USAGE_ENTERPRISE_DAILY_TOKEN_LIMIT` | 500000 |

`-1` means unlimited. A tenant with any other plan value gets the `FREE` limit. These are defaults of
this application, not Groq limits. Once the limit is reached, chat returns `429` `E006` with
`Retry-After` set to the seconds until midnight UTC.

The limit can be exceeded. It is checked before the call and the tokens are added after it, so the
request that crosses the limit completes, and so does every other request already running at that time.

The counts come from Groq. If it sends none, they are estimated, which leaves out reasoning tokens.
A failed call counts as a request with no tokens. Blocked and limited calls are not counted.

### Audit

Every call that reaches these checks writes one `audit_log` row: tenant, session, action, outcome, error
code, tokens, latency and the number of masked values. It holds no message, prompt or reply text.
Requests refused earlier, such as a message to a closed session, have no row. If the row cannot be
written, the chat still succeeds and a warning is logged.

| Variable | Default | Meaning |
|---|---|---|
| `SUPPORTDESK_AUDIT_RETENTION_DAYS` | 90 | How long audit rows are kept |
| `SUPPORTDESK_USAGE_RETENTION_DAYS` | 400 | How long daily usage records are kept |

The session sweep also removes rows older than these.

## Analytics

`summary` returns totals and `daily` one entry per day, for the tenant's own key or the admin key:

```powershell
$headers = @{ "X-API-Key" = "<tenant key>" }
$analytics = "http://localhost:8080/api/v1/tenants/1/analytics"
Invoke-RestMethod -Uri "$analytics/summary?from=2026-12-10&to=2026-12-16" -Headers $headers
Invoke-RestMethod -Uri "$analytics/daily?from=2026-12-10&to=2026-12-16" -Headers $headers
```

`from` and `to` are UTC days and both are included. `to` defaults to today and `from` to six days before
`to`. A bad date, `from` after `to`, `from` in the future or a range that is too long returns `400`
`E005`. `to` may be in the future; those days are zero.

| Variable | Default | Meaning |
|---|---|---|
| `SUPPORTDESK_ANALYTICS_MAX_RANGE_DAYS` | 90 | Most days in one request (`supportdesk.analytics.max-range-days`) |

How to read the numbers:

- They come from `audit_log`, so requests that have no audit row are not counted.
- `successRate` is successes divided by all requests, including blocked and limited ones.
- `averageLatencyMs` and `p95LatencyMs` cover successful calls only. The 95th percentile is interpolated
  between the two nearest values.
- `rateLimitedCount` covers only the tenant's plan limit. Rate limiting by the provider counts under
  `providerErrorCount`.
- `clientCancelledCount` counts streamed replies that the client left. They lower `successRate`.
- `sessionsStarted` counts sessions created in the range, whether or not a message was sent.

In `daily`, `usage` is the day's usage record, or `null` if there is none. Audit and usage counts can
differ by design: usage records leave out blocked and limited calls, and a call around midnight UTC can
fall on different days.

Daily request counts for days older than the audit retention period are zero by design, even where `usage`
still has numbers, because usage records are kept longer. Raising the maximum range does not bring the
audit rows back.

"Top questions" is intentionally not provided, because message text is not stored in the audit log.
Analytics never return messages, prompts, replies, customer references or session ids.

## Test

```powershell
.\mvnw clean verify
```

Tests never call Groq.
