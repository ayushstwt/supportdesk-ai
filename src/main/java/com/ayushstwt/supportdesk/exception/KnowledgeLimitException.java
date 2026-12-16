package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;

public class KnowledgeLimitException extends BaseException {

    public KnowledgeLimitException(String scope, int limit) {
        super(ErrorMessages.E004, scope, limit);
    }
}
