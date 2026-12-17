package com.ayushstwt.supportdesk.advisor;

import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.util.StringUtils;

final class Replies {

    private Replies() {
    }

    static String text(ChatClientResponse response) {
        if (response.chatResponse() == null || response.chatResponse().getResult() == null) {
            return "";
        }
        String text = response.chatResponse().getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    /** Whether the model gave a reason for stopping. Only the last part of a stream has one. */
    static boolean isFinished(ChatClientResponse response) {
        return response.chatResponse() != null && response.chatResponse().getResult() != null
                && StringUtils.hasText(response.chatResponse().getResult().getMetadata().getFinishReason());
    }
}
