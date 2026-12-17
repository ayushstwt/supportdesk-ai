package com.ayushstwt.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.TimeZone;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Runs every analytics test again with the JVM and the database session away from UTC. */
@TestPropertySource(properties =
        "spring.datasource.hikari.connection-init-sql=set time zone 'Asia/Kolkata'")
class AnalyticsTimeZoneTest extends AnalyticsIntegrationTest {

    private static final String ZONE = "Asia/Kolkata";
    private static final TimeZone ORIGINAL = TimeZone.getDefault();

    @BeforeAll
    static void leaveUtc() {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE));
    }

    @AfterAll
    static void restore() {
        TimeZone.setDefault(ORIGINAL);
    }

    @Test
    void reallyRunsOutsideUtc() {
        assertThat(TimeZone.getDefault().getID()).isEqualTo(ZONE);
        assertThat(jdbc.queryForObject("show time zone", String.class)).isEqualTo(ZONE);
    }
}
