package gr.skam.booking.exception;

/**
 * Thrown when a requested time slot is already taken by another booking.
 *
 * <p>Mapped to HTTP 409: the request is valid, but conflicts with the current state of
 * the schedule. Choosing another slot fixes it.
 */
public class BookingConflictException extends RuntimeException {

    /**
     * Creates the exception with a message that is safe to show to API clients.
     *
     * @param message why the slot is not available, without details of other customers
     */
    public BookingConflictException(String message) {
        super(message);
    }
}
