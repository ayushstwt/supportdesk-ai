package com.ayushstwt.supportdesk.advisor;

/** How a streamed reply ended. The first one decided is final, see {@link AiCall#tryEnd}. */
public enum StreamEnding {
    /** The model finished the reply. It is stored, even if the client is gone by now. */
    COMPLETED,
    FAILED,
    CLIENT_CANCELLED,
    TIMED_OUT
}
