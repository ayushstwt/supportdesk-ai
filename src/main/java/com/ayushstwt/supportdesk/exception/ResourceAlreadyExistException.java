package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;

public class ResourceAlreadyExistException extends BaseException {

    public ResourceAlreadyExistException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }
}
