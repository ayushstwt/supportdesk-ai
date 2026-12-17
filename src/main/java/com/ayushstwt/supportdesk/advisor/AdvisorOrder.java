package com.ayushstwt.supportdesk.advisor;

import org.springframework.core.Ordered;

/**
 * Lower values see the request first and the response last. Spring AI's tool calling advisor sits at
 * +300 and the session memory advisor at +1000.
 */
final class AdvisorOrder {

    static final int AUDIT = Ordered.HIGHEST_PRECEDENCE + 50;
    static final int GUARDRAIL = Ordered.HIGHEST_PRECEDENCE + 100;
    static final int PII = Ordered.HIGHEST_PRECEDENCE + 200;
    static final int USAGE = Ordered.HIGHEST_PRECEDENCE + 250;
    /** Inside the memory advisor, where the prompt includes the history. */
    static final int PROMPT_SIZE = Ordered.HIGHEST_PRECEDENCE + 1100;
    /** Innermost: decides whether a streamed reply is complete before the memory advisor stores it. */
    static final int STREAM_GATE = Ordered.HIGHEST_PRECEDENCE + 1200;

    private AdvisorOrder() {
    }
}
