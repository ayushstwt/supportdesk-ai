package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import lombok.Getter;

@Getter
public abstract class BaseException extends RuntimeException {

    private final ErrorMessages errorMessage;

    protected BaseException(ErrorMessages errorMessage, Object... args) {
        super(args == null || args.length == 0 ? errorMessage.getMessage() : errorMessage.format(args));
        this.errorMessage = errorMessage;
    }
}
