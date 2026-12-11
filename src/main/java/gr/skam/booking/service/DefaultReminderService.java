package gr.skam.booking.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.ReminderStatus;
import gr.skam.booking.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultReminderService implements ReminderService {

    /** How long before the appointment the reminder goes out. */
    private static final Duration REMINDER_LEAD_TIME = Duration.ofHours(24);

    private final BookingRepository bookings;
    private final CancelTokens tokens;
    private final Clock clock;

    DefaultReminderService(BookingRepository bookings, CancelTokens tokens, Clock clock) {
        this.bookings = bookings;
        this.tokens = tokens;
        this.clock = clock;
    }

    // Not read-only: each due booking gets a new cancel token hash. A read-only
    // transaction would set Hibernate's flush mode to MANUAL and silently drop it.
    @Override
    @Transactional
    public List<ReminderMessage> dueReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        // The records are built while the transaction is open; afterwards nothing lazy
        // is left to load.
        return bookings.findDueForReminder(now, now.plus(REMINDER_LEAD_TIME))
                .stream()
                .map(this::prepare)
                .toList();
    }

    @Override
    @Transactional
    public void markSent(long bookingId) {
        // A managed entity: the change is written by dirty checking at commit.
        bookings.findById(bookingId)
                .ifPresent(booking -> booking.markReminderSent(clock.instant()));
    }

    @Override
    @Transactional
    public Optional<ReminderStatus> recordFailedAttempt(long bookingId) {
        return bookings.findById(bookingId)
                .map(booking -> {
                    booking.recordFailedReminderAttempt();
                    return booking.getReminderStatus();
                });
    }

    @Override
    @Transactional
    public void markUndeliverable(long bookingId) {
        bookings.findById(bookingId).ifPresent(Booking::markReminderUndeliverable);
    }

    // The hash is written at commit, when dueReminders returns: before the scheduler
    // sends anything, so a link in a sent email always works.
    private ReminderMessage prepare(Booking booking) {
        String token = tokens.newToken();
        booking.replaceCancelTokenHash(CancelTokens.hash(token));
        return ReminderMessage.from(booking, token);
    }
}
