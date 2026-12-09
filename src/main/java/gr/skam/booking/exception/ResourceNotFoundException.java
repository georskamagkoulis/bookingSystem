package gr.skam.booking.exception;

/**
 * Thrown when a requested business, offering or booking does not exist, or is not
 * visible to the caller.
 *
 * <p>Mapped to HTTP 404. A resource of another business is reported the same way as a
 * missing one, so that callers cannot discover which ids exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with a message that is safe to show to API clients.
     *
     * @param message what was not found, without internal details
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
