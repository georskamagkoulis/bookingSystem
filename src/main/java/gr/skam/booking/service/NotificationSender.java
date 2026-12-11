package gr.skam.booking.service;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.exception.NotificationFailedException;

/**
 * Delivers an appointment reminder to the customer over one channel.
 *
 * <p>Exactly one implementation is active: email when an SMTP server is configured,
 * otherwise one that only logs. A new channel, such as SMS, is added as a new
 * implementation, without changing the scheduler that calls this interface.
 *
 * <p>Implementations run on the scheduler thread, outside any transaction, and must not
 * log or put into exception messages any personal data; the booking id is enough.
 */
public interface NotificationSender {

    /**
     * Sends one reminder.
     *
     * <p>Returning normally means the channel accepted the message, so the booking may be
     * marked as reminded. Delivery to the customer's inbox is not guaranteed.
     *
     * @param reminder what to send and to whom
     * @throws NotificationFailedException if the channel did not accept the message;
     *         {@link NotificationFailedException#isPermanent()} tells the caller whether
     *         a later attempt can succeed
     */
    void sendReminder(ReminderMessage reminder);
}
