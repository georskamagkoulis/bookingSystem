package gr.skam.booking.service;

import gr.skam.booking.dto.ReminderMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stands in for email when no SMTP server is configured, as in development and tests.
 *
 * <p>Only logs the booking id, never names, phones or email addresses (GDPR). Its
 * condition is the exact opposite of {@link EmailNotificationSender}'s: matching when
 * {@code spring.mail.host} is missing (or {@code false}, the only value the other
 * condition rejects), so exactly one {@link NotificationSender} bean ever exists.
 */
@Component
@ConditionalOnProperty(prefix = "spring.mail", name = "host", havingValue = "false",
        matchIfMissing = true)
class LoggingNotificationSender implements NotificationSender {

    private static final Logger LOG = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public void sendReminder(ReminderMessage reminder) {
        LOG.info("No SMTP host configured; reminder for booking {} only logged",
                reminder.bookingId());
    }
}
