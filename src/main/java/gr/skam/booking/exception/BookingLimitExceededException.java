package gr.skam.booking.exception;

/**
 * Thrown when a phone number already holds as many upcoming bookings at a shop as it may.
 *
 * <p>A kind of {@link InvalidBookingException}, so it is answered with the same HTTP 422:
 * the request is well-formed but breaks a booking rule. Being its own type lets the
 * service tests tell this rule apart from the others. Its message is generic on purpose:
 * it must not confirm to a stranger that a phone number already has bookings.
 */
public class BookingLimitExceededException extends InvalidBookingException {

    /**
     * Creates the exception with a message that is safe to show to API clients.
     *
     * @param message a message that is safe to show, revealing nothing about the phone
     */
    public BookingLimitExceededException(String message) {
        super(message);
    }
}
