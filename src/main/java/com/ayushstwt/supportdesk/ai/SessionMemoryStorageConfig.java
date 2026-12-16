package com.ayushstwt.supportdesk.ai;

import org.springframework.ai.model.session.autoconfigure.SessionServiceDecorator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SessionMemoryStorageConfig {

    @Bean
    SessionServiceDecorator replyTextOnly() {
        return ReplyTextOnlySessionService::new;
    }
}
