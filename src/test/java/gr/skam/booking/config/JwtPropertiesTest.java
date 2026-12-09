package gr.skam.booking.config;

import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/** Checks that the application refuses to start with a weak or missing token key. */
class JwtPropertiesTest {

    private static final String KEY_32_BYTES = Base64.getEncoder().encodeToString(new byte[32]);
    private static final Duration TWO_HOURS = Duration.ofHours(2);

    @Test
    void acceptsA256BitKeyAndBuildsAnHmacKey() {
        JwtProperties jwt = new JwtProperties(KEY_32_BYTES, TWO_HOURS);

        assertThat(jwt.signingKey().getAlgorithm()).isEqualTo("HmacSHA256");
        assertThat(jwt.signingKey().getEncoded()).hasSize(32);
    }

    @Test
    void refusesAMissingOrBlankKey() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(null, TWO_HOURS))
                .withMessageContaining("BOOKING_JWT_SECRET");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties("  ", TWO_HOURS));
    }

    @Test
    void refusesAShortKey() {
        String key31Bytes = Base64.getEncoder().encodeToString(new byte[31]);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(key31Bytes, TWO_HOURS))
                .withMessageContaining("32 bytes");
    }

    @Test
    void refusesAKeyThatIsNotBase64WithoutEchoingIt() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties("not*base64*secret", TWO_HOURS))
                .withMessageNotContaining("not*base64*secret");
    }

    @Test
    void refusesALifetimeOutsideOneMinuteToOneDay() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(KEY_32_BYTES, null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(KEY_32_BYTES, Duration.ofSeconds(59)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(KEY_32_BYTES, Duration.ofHours(25)));
    }

    @Test
    void toStringHidesTheKey() {
        assertThat(new JwtProperties(KEY_32_BYTES, TWO_HOURS).toString())
                .doesNotContain(KEY_32_BYTES)
                .contains("***");
    }
}
