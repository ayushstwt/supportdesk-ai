package com.ayushstwt.supportdesk.ai;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import okhttp3.Call;
import okhttp3.Interceptor;
import okhttp3.Response;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Closes the connection to the provider when a stream is cancelled. The provider library only closes
 * the response, which waits until the model sends its next piece, and that can take minutes.
 */
@Component
class AbortableCalls implements OpenAiHttpClientBuilderCustomizer, Interceptor {

    /** Links a request to its stream. Removed before the request is sent. */
    static final String HEADER = "X-Abortable-Call";

    private final Map<String, Handle> running = new ConcurrentHashMap<>();

    /** @param stream creates the stream for the given value of {@link #HEADER} */
    <T> Flux<T> abortOnCancel(Function<String, Flux<T>> stream) {
        return Flux.using(() -> {
            String id = UUID.randomUUID().toString();
            running.put(id, new Handle());
            return id;
        }, id -> stream.apply(id).doOnCancel(() -> running.get(id).abort()), running::remove);
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        String id = chain.request().header(HEADER);
        if (id == null) {
            return chain.proceed(chain.request());
        }
        Handle handle = running.get(id);
        if (handle == null || !handle.attach(chain.call())) {
            throw new IOException("Cancelled before the request was sent");
        }
        return chain.proceed(chain.request().newBuilder().removeHeader(HEADER).build());
    }

    @Override
    public void customize(SpringAiOpenAiHttpClient.Builder builder) {
        builder.interceptor(this);
    }

    private static final class Handle {

        private Call call;
        private boolean aborted;

        synchronized boolean attach(Call started) {
            call = started;
            return !aborted;
        }

        synchronized void abort() {
            aborted = true;
            if (call != null) {
                call.cancel();
            }
        }
    }
}
