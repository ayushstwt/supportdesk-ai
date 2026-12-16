package com.ayushstwt.supportdesk.advisor;

import org.springframework.ai.chat.client.ChatClientResponse;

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
}
