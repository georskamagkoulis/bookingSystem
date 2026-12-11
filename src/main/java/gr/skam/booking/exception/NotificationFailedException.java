package gr.skam.booking.exception;

/**
 * Thrown when a reminder could not be handed over to its channel, for example because
 * the mail server is down or refused the message.
 *
 * <p>Every {@code NotificationSender} reports failures with this one type, whatever the
 * channel (email now, SMS later), so the scheduler does not depend on mail classes. The
 * channel decides whether trying again can help: a <em>permanent</em> failure (the
 * recipient's address was rejected) never succeeds later, a <em>temporary</em> one (server
 * down, timeout, mailbox full) might. The message never contains personal data; the
 * original exception is kept as the cause.
 */
public final class NotificationFailedException extends RuntimeException {

    private final boolean permanentFailure;

    private NotificationFailedException(String message, Throwable cause,
            boolean permanentFailure) {
        super(message, cause);
        this.permanentFailure = permanentFailure;
    }

    /**
     * Creates a failure that may go away, so the reminder is worth trying again.
     *
     * @param message what failed, without names, phones or email addresses
     * @param cause the exception of the channel, for example a {@code MailException}
     * @return the exception, ready to throw
     */
    public static NotificationFailedException temporary(String message, Throwable cause) {
        return new NotificationFailedException(message, cause, false);
    }

    /**
     * Creates a failure that will happen again on every attempt, such as a rejected address.
     *
     * @param message what failed, without names, phones or email addresses
     * @param cause the exception of the channel, for example a {@code MailException}
     * @return the exception, ready to throw
     */
    public static NotificationFailedException permanent(String message, Throwable cause) {
        return new NotificationFailedException(message, cause, true);
    }

    /**
     * Tells whether trying again is pointless.
     *
     * @return {@code true} if the reminder can never be delivered this way
     */
    public boolean isPermanent() {
        return permanentFailure;
    }
}
