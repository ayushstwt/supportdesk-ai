package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import lombok.Getter;

@Getter
public class UsageLimitException extends ServiceException {

    private final long retryAfterSeconds;

    public UsageLimitException(long retryAfterSeconds) {
        super(ErrorMessages.E006);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
