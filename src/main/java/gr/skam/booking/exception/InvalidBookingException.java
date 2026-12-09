package gr.skam.booking.exception;

/**
 * Thrown when a well-formed booking request breaks a scheduling rule, such as a start
 * time in the past or outside opening hours.
 *
 * <p>Mapped to HTTP 422: every field has the right shape (otherwise Bean Validation
 * would already have answered 400), but the values cannot be accepted.
 */
public class InvalidBookingException extends RuntimeException {

    /**
     * Creates the exception with a message that is safe to show to API clients.
     *
     * @param message which rule the request breaks
     */
    public InvalidBookingException(String message) {
        super(message);
    }
}
