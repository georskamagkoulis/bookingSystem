package gr.skam.booking.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The limit counts UTF-8 bytes, not characters: a Greek letter takes two bytes. */
class BcryptLimitTest {

    @Test
    void acceptsExactly72Bytes() {
        assertThat(BcryptLimit.fits("a".repeat(72))).isTrue();
        assertThat(BcryptLimit.fits("β".repeat(36))).isTrue();
    }

    @Test
    void refusesOneByteMore() {
        assertThat(BcryptLimit.fits("a".repeat(73))).isFalse();
        // 36 characters, but 73 bytes.
        assertThat(BcryptLimit.fits("β".repeat(36) + "a")).isFalse();
    }
}
