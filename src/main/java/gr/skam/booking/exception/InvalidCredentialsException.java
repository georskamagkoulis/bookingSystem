package gr.skam.booking.exception;

/**
 * Thrown when a login fails, whatever the reason.
 *
 * <p>Mapped to HTTP 401 with one fixed message, so that callers cannot tell an unknown
 * email from a wrong password or a disabled account.
 */
public class InvalidCredentialsException extends RuntimeException {

    /** Creates the exception with the one message every failed login gets. */
    public InvalidCredentialsException() {
        super("Wrong email or password");
    }
}
