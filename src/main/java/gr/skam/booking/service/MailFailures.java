package gr.skam.booking.service;

import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;

/**
 * Tells apart mail failures that can never succeed from those worth trying again.
 *
 * <p>Permanent: the SMTP server rejected the recipient's address, or the address could
 * not even be written into a message. Jakarta Mail reports a rejected recipient as a
 * {@link SendFailedException} whose <em>invalid</em> addresses are not empty; its SMTP
 * transport puts every recipient answered with a 5xx code there (for example {@code 550
 * no such user}), and those answered with 4xx (mailbox full, greylisting) among the
 * valid unsent ones. Everything else (no connection, timeout, login refused) is
 * temporary: an operator can fix it, or it passes by itself.
 */
final class MailFailures {

    /** Stops the walk through causes on a cyclic or absurdly deep chain. */
    private static final int MAX_CAUSE_DEPTH = 10;

    private MailFailures() {
    }

    static boolean isPermanent(MailException failure) {
        if (failure instanceof MailParseException) {
            return true;
        }
        if (failure instanceof MailSendException send) {
            // Spring keeps the exception of each failed message apart from its own cause.
            for (Exception perMessage : send.getMessageExceptions()) {
                if (rejectsRecipient(perMessage)) {
                    return true;
                }
            }
        }
        return rejectsRecipient(failure.getCause());
    }

    // MessagingException.getCause() returns its "next" exception, so this walk also
    // follows the chain Jakarta Mail builds of one exception per rejected address.
    private static boolean rejectsRecipient(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (current instanceof SendFailedException sendFailed
                    && hasAddresses(sendFailed.getInvalidAddresses())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static boolean hasAddresses(Address[] addresses) {
        return addresses != null && addresses.length > 0;
    }
}
