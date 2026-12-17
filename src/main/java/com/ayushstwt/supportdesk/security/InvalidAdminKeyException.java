package com.ayushstwt.supportdesk.security;

/** Stops the application at startup. The message must never contain the key. */
class InvalidAdminKeyException extends IllegalStateException {

    InvalidAdminKeyException(int minLength) {
        super("SUPPORTDESK_ADMIN_API_KEY must be set and have at least " + minLength + " characters");
    }
}
