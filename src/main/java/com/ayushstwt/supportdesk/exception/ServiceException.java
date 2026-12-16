package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;

public class ServiceException extends BaseException {

    public ServiceException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }

    public ServiceException(ErrorMessages errorMessage, Throwable cause) {
        super(errorMessage);
        initCause(cause);
    }
}
