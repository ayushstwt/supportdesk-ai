package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Data of a "token" event: the next piece of the reply. */
public record StreamTokenEvent(@Schema(example = "We are ") String text) {

    // Frameworks log objects at debug level, and replies must not be logged
    @Override
    public String toString() {
        return "StreamTokenEvent[hidden]";
    }
}
