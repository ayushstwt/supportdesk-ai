package com.ayushstwt.supportdesk.constants;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorMessages {
    E001(HttpStatus.NOT_FOUND, "Tenant with id %s not found"),
    E002(HttpStatus.NOT_FOUND, "Chat session with id %s not found"),
    E003(HttpStatus.GONE, "Chat session has expired"),
    E004(HttpStatus.UNPROCESSABLE_CONTENT, "Knowledge exceeds the %s limit of %s tokens"),
    E005(HttpStatus.BAD_REQUEST, "Validation failed"),
    E006(HttpStatus.TOO_MANY_REQUESTS, "Usage limit reached for this plan"),
    E007(HttpStatus.BAD_REQUEST, "Message blocked by guardrails"),
    E008(HttpStatus.BAD_GATEWAY, "AI provider is unavailable"),
    E009(HttpStatus.CONFLICT, "%s already exists"),
    E010(HttpStatus.NOT_FOUND, "Knowledge entry with id %s not found"),
    E011(HttpStatus.CONFLICT, "Chat session is closed"),
    E012(HttpStatus.CONFLICT, "Another message is being processed for this session"),
    E013(HttpStatus.UNAUTHORIZED, "Authentication required or API key invalid"),
    E014(HttpStatus.FORBIDDEN, "Not allowed to access this tenant"),
    // E015 is retired and must not be reused
    E016(HttpStatus.NOT_FOUND, "API key with id %s not found"),
    E017(HttpStatus.GATEWAY_TIMEOUT, "The reply took too long");

    private final HttpStatus httpStatus;
    private final String message;

    ErrorMessages(HttpStatus httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public String format(Object... args) {
        return String.format(message, args);
    }
}
