package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import lombok.Getter;

/** The AI provider rejected the call because of its rate limit. */
@Getter
public class AiRateLimitException extends ServiceException {

    /** Value of the provider's Retry-After header, or null when it sent none. */
    private final String retryAfter;

    public AiRateLimitException(String retryAfter, Throwable cause) {
        super(ErrorMessages.E008, cause);
        this.retryAfter = retryAfter;
    }

    @Override
    public String getMessage() {
        return "AI provider rate limit reached. Please retry shortly.";
    }
}
