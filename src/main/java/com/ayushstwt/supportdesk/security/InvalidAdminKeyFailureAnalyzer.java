package com.ayushstwt.supportdesk.security;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** Replaces the stack trace with a short explanation. Registered in META-INF/spring.factories. */
class InvalidAdminKeyFailureAnalyzer extends AbstractFailureAnalyzer<InvalidAdminKeyException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, InvalidAdminKeyException cause) {
        return new FailureAnalysis(cause.getMessage(),
                "Set SUPPORTDESK_ADMIN_API_KEY to a long random value and start again. The README shows how to"
                        + " generate one.", cause);
    }
}
