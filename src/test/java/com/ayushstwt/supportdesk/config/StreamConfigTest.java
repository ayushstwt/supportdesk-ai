package com.ayushstwt.supportdesk.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class StreamConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SessionConfig.class, StreamConfig.class);

    @Test
    void startsWithTheDefaults() {
        runner.run(context -> assertThat(context).hasNotFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2m", "3m"})
    void refusesAStreamThatCanOutliveTheLease(String maxDuration) {
        runner.withPropertyValues("supportdesk.stream.max-duration=" + maxDuration)
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("must be shorter than supportdesk.session.message-lease"));
    }

    @Test
    void refusesADurationOfZero() {
        runner.withPropertyValues("supportdesk.stream.keep-alive-interval=0s")
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("stream durations must be positive"));
    }
}
