package gr.skam.booking.service;

import java.nio.charset.StandardCharsets;

/**
 * The password length limit of BCrypt, shared by login and account creation.
 *
 * <p>BCrypt uses only the first 72 bytes of a password and Spring's encoder throws on
 * longer ones. Such passwords are refused, never silently cut, so both services must
 * agree on exactly the same limit.
 */
final class BcryptLimit {

    /** The most bytes of a password, in UTF-8, that BCrypt uses. */
    static final int MAX_PASSWORD_BYTES = 72;

    private BcryptLimit() {
    }

    /**
     * Tells whether BCrypt can use the whole password.
     *
     * @param password the password, not null
     * @return {@code true} if its UTF-8 form has at most {@link #MAX_PASSWORD_BYTES} bytes
     */
    static boolean fits(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }
}
