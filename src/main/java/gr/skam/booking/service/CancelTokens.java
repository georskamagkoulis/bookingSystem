package gr.skam.booking.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Makes the secret tokens of the customers' cancel links, and the hashes stored for them.
 *
 * <p>A token is 32 random bytes (256 bits) written in Base64url without padding, so it is
 * always 43 characters that need no escaping in a URL. Only its SHA-256 hash is stored:
 * whoever reads the database (a backup, a leaked dump) cannot rebuild a working link.
 * Plain SHA-256 is enough, unlike for passwords: the input is already 256 random bits,
 * so there is nothing to guess and no need for a slow hash.
 */
@Component
class CancelTokens {

    private static final int TOKEN_BYTES = 32;

    /** Exactly what {@link #newToken} produces: 43 characters of the Base64url alphabet. */
    private static final Pattern TOKEN_SHAPE = Pattern.compile("[A-Za-z0-9_-]{43}");

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom random;

    CancelTokens(SecureRandom random) {
        this.random = random;
    }

    // A new secret every call; the caller stores hash(token) and hands out the token.
    String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return BASE64_URL.encodeToString(bytes);
    }

    // Lower-case hex, 64 characters: the value of the booking's unique hash column.
    static String hash(String token) {
        try {
            // A new digest per call: MessageDigest keeps state and is not thread-safe.
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // Every Java platform must provide SHA-256, so this means a broken runtime.
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    // Lets callers turn any malformed value into the same 404, without a database query.
    static boolean hasTokenShape(String candidate) {
        return TOKEN_SHAPE.matcher(candidate).matches();
    }
}
