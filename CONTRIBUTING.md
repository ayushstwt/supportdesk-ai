# Contributing

For anything larger than a small fix, please open an issue first. Report security problems as described in
[SECURITY.md](SECURITY.md), not in an issue.

## Build and test

You need JDK 21 and a running Docker. No Groq key is needed: the tests never call Groq.

```powershell
.\mvnw clean verify
```

On Linux and macOS, use `sh ./mvnw clean verify`. To run the application, see the
[README](README.md#quickstart).

## Guidelines

- Every response uses the `ApiResponse` envelope, and every error has a code in `ErrorMessages`.
- Return DTOs from controllers, never entities.
- Change the database with a new Flyway migration. Never edit an existing one.
- Never log messages, prompts, replies or keys, at any level.
- Add tests for new behavior, and keep the README in step with the code.

## Commits

- One topic per commit.
- The subject is short and starts with a verb: `Add tenant analytics`, not `Added` or `Adds`.
- If the reason is not obvious, explain it in the body.

By contributing, you agree that your work is licensed under the [Apache License 2.0](LICENSE).
