package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.exception.ServiceException;
import java.util.function.Consumer;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

/**
 * The innermost advisor of a streamed call. A request that gets here has passed every check. On the
 * way back it decides whether the reply is complete, before the memory advisor can store it.
 */
@Component
public class StreamGateAdvisor implements StreamAdvisor {

    // The same failure can also arrive after the cancellation. Reactor would log it with a stack trace
    private static final String ON_ERROR_DROPPED = "reactor.onErrorDropped.local";
    private static final Consumer<Throwable> IGNORE = failure -> { };

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        AiCall call = AiCall.of(request);
        call.admit();
        Progress progress = new Progress();
        return chain.nextStream(request)
                .doOnNext(progress::add)
                .concatWith(Flux.defer(() -> {
                    // A dropped connection looks like a normal end, but has no finish reason
                    if (!progress.finished || !progress.hasText) {
                        return Flux.error(new ServiceException(ErrorMessages.E008));
                    }
                    // Already cancelled or timed out: the cancellation is on its way
                    return call.tryEnd(StreamEnding.COMPLETED) ? Flux.empty() : Flux.never();
                }))
                // Closing the connection to cancel makes the call fail, which is not the provider's fault
                .onErrorResume(failure -> call.getEnding() != null, failure -> Flux.never())
                .contextWrite(context -> context.put(ON_ERROR_DROPPED, IGNORE));
    }

    // Used by one thread at a time, as the signals of a stream are serialized
    private static final class Progress {

        private boolean hasText;
        private boolean finished;

        void add(ChatClientResponse response) {
            hasText |= StringUtils.hasText(Replies.text(response));
            finished |= Replies.isFinished(response);
        }
    }

    @Override
    public String getName() {
        return "streamGate";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.STREAM_GATE;
    }
}
