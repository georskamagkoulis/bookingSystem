package gr.skam.booking.exception;

/**
 * Thrown when a reminder could not be handed over to its channel, for example because
 * the mail server is down or refused the message.
 *
 * <p>Every {@code NotificationSender} reports failures with this one type, whatever the
 * channel (email now, SMS later), so the scheduler does not depend on mail classes. The
 * message never contains personal data; the original exception is kept as the cause.
 */
public class NotificationFailedException extends RuntimeException {

    /**
     * Creates the exception, keeping the channel's own exception as the cause.
     *
     * @param message what failed, without names, phones or email addresses
     * @param cause the exception of the channel, for example a {@code MailException}
     */
    public NotificationFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
