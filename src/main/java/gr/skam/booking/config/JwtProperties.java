package gr.skam.booking.config;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the owners' login tokens, read from {@code booking.jwt.*}.
 *
 * <p>The secret signs and checks every token, so anyone who knows it can log in as any
 * owner. It comes from the {@code BOOKING_JWT_SECRET} environment variable and never from
 * the code. The application refuses to start without a strong enough one, instead of
 * running with a weak or empty key.
 *
 * @param secret the HMAC key in Base64; at least 32 bytes (256 bits) once decoded, as
 *               HS256 requires
 * @param ttl how long a token stays valid after login; between 1 minute and 24 hours
 */
@ConfigurationProperties("booking.jwt")
public record JwtProperties(String secret, Duration ttl) {

    /** HS256 needs a key at least as long as its 256-bit hash. */
    private static final int MIN_KEY_BYTES = 32;
    private static final Duration MIN_TTL = Duration.ofMinutes(1);
    private static final Duration MAX_TTL = Duration.ofHours(24);
    private static final String HMAC_SHA256 = "HmacSHA256";

    /**
     * Checks the settings when the application starts.
     *
     * @throws IllegalArgumentException if the secret is missing, not Base64 or shorter
     *         than 32 bytes, or if the lifetime is missing or outside 1 minute to 24 hours
     */
    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("booking.jwt.secret is not set: set the "
                    + "BOOKING_JWT_SECRET environment variable to a random Base64 key of "
                    + "at least " + MIN_KEY_BYTES + " bytes");
        }
        if (decode(secret).length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("booking.jwt.secret must decode to at least "
                    + MIN_KEY_BYTES + " bytes");
        }
        if (ttl == null || ttl.compareTo(MIN_TTL) < 0 || ttl.compareTo(MAX_TTL) > 0) {
            throw new IllegalArgumentException(
                    "booking.jwt.ttl must be between 1 minute and 24 hours, but got: " + ttl);
        }
    }

    /**
     * Builds the key that signs and checks the tokens.
     *
     * @return a new HMAC-SHA256 key made from the decoded secret
     */
    SecretKey signingKey() {
        return new SecretKeySpec(decode(secret), HMAC_SHA256);
    }

    /**
     * Describes the settings without the secret, so it never ends up in a log.
     *
     * @return the lifetime and a placeholder for the secret
     */
    @Override
    public String toString() {
        return "JwtProperties[secret=***, ttl=" + ttl + "]";
    }

    private static byte[] decode(String secret) {
        try {
            return Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("booking.jwt.secret is not valid Base64", e);
        }
    }
}
