package gr.skam.booking.config;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the production clock. The other tests replace it with a fixed clock, so this is
 * the only place that checks the shop's time zone, on which every booking time depends.
 */
class TimeConfigTest {

    @Test
    void clockRunsInAthensTime() {
        new ApplicationContextRunner()
                .withUserConfiguration(TimeConfig.class)
                .run(context -> assertThat(context.getBean(Clock.class).getZone())
                        .isEqualTo(ZoneId.of("Europe/Athens")));
    }
}
