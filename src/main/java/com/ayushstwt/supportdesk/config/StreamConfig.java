package com.ayushstwt.supportdesk.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(StreamProperties.class)
public class StreamConfig {

    public StreamConfig(StreamProperties stream, SessionProperties session) {
        // Otherwise a second message could start while the first is still being answered
        if (stream.maxDuration().compareTo(session.messageLease()) >= 0) {
            throw new IllegalStateException("supportdesk.stream.max-duration (" + stream.maxDuration()
                    + ") must be shorter than supportdesk.session.message-lease (" + session.messageLease() + ")");
        }
    }
}
