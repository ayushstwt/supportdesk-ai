package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.exception.AiRateLimitException;
import com.ayushstwt.supportdesk.exception.BaseException;
import com.ayushstwt.supportdesk.exception.ServiceException;
import com.openai.errors.RateLimitException;
import java.util.function.Supplier;
import org.springframework.util.StringUtils;

/** Maps every provider failure, including an empty reply, to the application's errors. */
final class LlmCalls {

    private LlmCalls() {
    }

    static String reply(Supplier<String> call) {
        String reply;
        try {
            reply = call.get();
        } catch (BaseException e) {
            // Our own refusals, such as a blocked message or a used up limit, keep their code
            throw e;
        } catch (RateLimitException e) {
            throw new AiRateLimitException(retryAfter(e), e);
        } catch (RuntimeException e) {
            throw new ServiceException(ErrorMessages.E008, e);
        }
        if (!StringUtils.hasText(reply)) {
            throw new ServiceException(ErrorMessages.E008);
        }
        return reply;
    }

    // Only a delay in seconds or an HTTP date is passed on to the client
    private static String retryAfter(RateLimitException e) {
        return e.headers().values("retry-after").stream()
                .filter(value -> value.matches("\\d{1,6}|[A-Z][a-z]{2}, \\d{2} [A-Z][a-z]{2} \\d{4} [0-9:]{8} GMT"))
                .findFirst()
                .orElse(null);
    }
}
