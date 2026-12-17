package com.ayushstwt.supportdesk.exception;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.ApiError;
import java.util.List;
import lombok.Getter;

/** A request that is well formed but fails a check that annotations cannot express. */
@Getter
public class InvalidRequestException extends BaseException {

    private final transient List<ApiError> errors;

    public InvalidRequestException(String field, String message) {
        super(ErrorMessages.E005);
        this.errors = List.of(new ApiError(field, message));
    }
}
