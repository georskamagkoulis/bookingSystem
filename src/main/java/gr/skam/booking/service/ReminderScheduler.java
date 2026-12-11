package gr.skam.booking.service;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.entity.ReminderStatus;
import gr.skam.booking.exception.NotificationFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends the due appointment reminders at a fixed delay (every 5 minutes by default).
 *
 * <p>Only triggers the work: which reminders are due and recording how each attempt
 * ended is {@link ReminderService}'s job, delivering them is {@link NotificationSender}'s.
 * It has no transaction itself; each call to {@link ReminderService} goes through that
 * bean's proxy and gets its own transaction.
 *
 * <p>A reminder is marked sent only after the sender accepted it. A failure is logged by
 * booking id only. A permanent failure (address rejected) gives the reminder up at once;
 * a temporary one leaves it due, so the next run tries again, up to
 * {@value gr.skam.booking.entity.Booking#MAX_REMINDER_ATTEMPTS} attempts in total and
 * never after the appointment has started. One failure does not stop the other reminders
 * of the same run.
 *
 * <p>Delivery is at-least-once: if sending succeeds but marking it sent fails (database
 * down), the run stops and the same reminder goes out again at the next run. A duplicate
 * reminder is a smaller harm than a missed one, which is what reminders exist to prevent.
 * Likewise a booking cancelled in the seconds between reading and sending may still get
 * its reminder.
 */
@Component
class ReminderScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminders;
    private final NotificationSender sender;

    ReminderScheduler(ReminderService reminders, NotificationSender sender) {
        this.reminders = reminders;
        this.sender = sender;
    }

    // Fixed delay, not fixed rate: the next run starts a full interval after this one
    // ends, so a slow mail server can never make runs pile up.
    @Scheduled(fixedDelayString = "${booking.reminders.interval:PT5M}")
    void sendDueReminders() {
        for (ReminderMessage reminder : reminders.dueReminders()) {
            sendOne(reminder);
        }
    }

    private void sendOne(ReminderMessage reminder) {
        try {
            sender.sendReminder(reminder);
            reminders.markSent(reminder.bookingId());
        } catch (NotificationFailedException e) {
            recordFailure(reminder.bookingId(), e);
        }
    }

    // Logs only the exception's message, which the sender contract keeps free of personal
    // data; the cause's own message may contain the email address (GDPR).
    private void recordFailure(long bookingId, NotificationFailedException failure) {
        if (failure.isPermanent()) {
            reminders.markUndeliverable(bookingId);
            LOG.warn("{}; permanent failure, reminder given up", failure.getMessage());
            return;
        }
        boolean givenUp = reminders.recordFailedAttempt(bookingId)
                .filter(ReminderStatus.UNDELIVERABLE::equals)
                .isPresent();
        LOG.warn(givenUp ? "{}; last allowed attempt, reminder given up"
                : "{}; retrying at the next run", failure.getMessage());
    }
}
