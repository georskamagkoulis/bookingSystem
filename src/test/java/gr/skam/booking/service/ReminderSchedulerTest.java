package gr.skam.booking.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import gr.skam.booking.dto.OwnerBookingResponse;
import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.ReminderStatus;
import gr.skam.booking.exception.NotificationFailedException;
import gr.skam.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests which bookings get a reminder and when they count as sent, against H2 and with
 * the clock fixed at Monday 2 March 2026, 10:05 in Athens.
 *
 * <p>The scheduler is created by hand with a recording sender, so no mail server, no
 * background thread and no waiting are involved: each test calls one run directly.
 */
@DataJpaTest
@Import({DefaultReminderService.class, ServiceTestSupport.FixedClockConfig.class,
        ServiceTestSupport.TokenConfig.class})
class ReminderSchedulerTest {

    /** "Now" as the shop's local time; see {@link ServiceTestSupport#NOW}. */
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.of(2026, 3, 2, 10, 5);

    private final ReminderService reminderService;
    private final TestEntityManager em;
    private final BookingRepository bookings;

    private ServiceTestSupport.Shop shop;
    private Customer nikos;
    private RecordingSender sender;
    private ReminderScheduler scheduler;

    ReminderSchedulerTest(ReminderService reminderService, TestEntityManager em,
            BookingRepository bookings) {
        this.reminderService = reminderService;
        this.em = em;
        this.bookings = bookings;
    }

    @BeforeEach
    void setUp() {
        shop = ServiceTestSupport.saveShops(em);
        nikos = em.persist(new Customer(shop.barber(), "6912345678"));
        sender = new RecordingSender();
        scheduler = new ReminderScheduler(reminderService, sender);
    }

    @Test
    void sendsReminderForBookingStarting23HoursAheadAndMarksIt() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(sender.sentIds()).containsExactly(booking.getId());
        assertThat(reloaded(booking).getReminderSentAt()).contains(NOW);
    }

    @Test
    void reminderCarriesTheBookingsOwnDetails() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(sender.sent).singleElement()
                .usingRecursiveComparison()
                .ignoringFields("cancelToken")
                .isEqualTo(new ReminderMessage(booking.getId(), "Nikos P", "nikos@example.com",
                        "Kostas Barber", "2101234567", "Haircut", LOCAL_NOW.plusHours(23),
                        "not compared"));
    }

    @Test
    void doesNotSendForBookingStarting25HoursAhead() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(25), "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(sender.sent).isEmpty();
        assertThat(reloaded(booking).getReminderSentAt()).isEmpty();
    }

    @Test
    void windowIncludesExactly24HoursAheadButNotAStartExactlyNow() {
        Booking atLimit = bookAt(LOCAL_NOW.plusHours(24), "nikos@example.com");
        bookAt(LOCAL_NOW, "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(sender.sentIds()).containsExactly(atLimit.getId());
    }

    @Test
    void doesNotSendTheSameReminderTwice() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");

        scheduler.sendDueReminders();
        scheduler.sendDueReminders();

        assertThat(sender.sentIds()).containsExactly(booking.getId());
    }

    @Test
    void doesNotSendForCancelledBooking() {
        bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com").cancel();

        scheduler.sendDueReminders();

        assertThat(sender.sent).isEmpty();
    }

    @Test
    void doesNotSendForBookingThatHasAlreadyStarted() {
        bookAt(LOCAL_NOW.minusMinutes(5), "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(sender.sent).isEmpty();
    }

    @Test
    void doesNotSendForBookingWithoutEmail() {
        bookAt(LOCAL_NOW.plusHours(23), null);

        scheduler.sendDueReminders();

        assertThat(sender.sent).isEmpty();
    }

    @Test
    void failedReminderIsNotMarkedAndIsRetriedAtTheNextRun() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");
        sender.failFor(booking.getId());

        scheduler.sendDueReminders();

        assertThat(sender.sent).isEmpty();
        assertThat(reloaded(booking).getReminderSentAt()).isEmpty();

        sender.recover();
        scheduler.sendDueReminders();

        assertThat(sender.sentIds()).containsExactly(booking.getId());
    }

    @Test
    void oneFailureDoesNotStopTheOtherReminders() {
        Booking failing = bookAt(LOCAL_NOW.plusHours(2), "nikos@example.com");
        Booking working = bookAt(LOCAL_NOW.plusHours(3), "other@example.com");
        sender.failFor(failing.getId());

        scheduler.sendDueReminders();

        assertThat(sender.sentIds()).containsExactly(working.getId());
        assertThat(reloaded(working).getReminderSentAt()).contains(NOW);
    }

    @Test
    void sentReminderIsMarkedSent() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");

        scheduler.sendDueReminders();

        assertThat(reloaded(booking).getReminderStatus()).isEqualTo(ReminderStatus.SENT);
    }

    @Test
    void rejectedAddressIsGivenUpAtOnceAndNeverRetried() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");
        sender.rejectAddressOf(booking.getId());

        scheduler.sendDueReminders();
        scheduler.sendDueReminders();

        assertThat(sender.attempts()).isEqualTo(1);
        assertThat(reloaded(booking).getReminderStatus())
                .isEqualTo(ReminderStatus.UNDELIVERABLE);
        assertThat(reloaded(booking).getReminderSentAt()).isEmpty();
    }

    @Test
    void temporaryFailuresAreRetriedUpToTheMaximumNumberOfAttempts() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");
        sender.failFor(booking.getId());

        runTimes(Booking.MAX_REMINDER_ATTEMPTS - 1);

        assertThat(reloaded(booking).getReminderStatus()).isEqualTo(ReminderStatus.PENDING);

        // The last allowed attempt, then one more run that must not try again.
        runTimes(2);

        assertThat(sender.attempts()).isEqualTo(Booking.MAX_REMINDER_ATTEMPTS);
        assertThat(reloaded(booking).getReminderStatus())
                .isEqualTo(ReminderStatus.UNDELIVERABLE);
    }

    @Test
    void ownerSeesTheReminderStatus() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");
        sender.rejectAddressOf(booking.getId());

        scheduler.sendDueReminders();

        assertThat(OwnerBookingResponse.from(reloaded(booking)).reminderStatus())
                .isEqualTo(ReminderStatus.UNDELIVERABLE);
    }

    @Test
    void storesOnlyTheHashOfTheCancelToken() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");

        scheduler.sendDueReminders();

        String token = sender.firstSentToken();
        assertThat(token).hasSize(43);
        em.flush();
        em.clear();
        assertThat(bookings.findByCancelTokenHash(CancelTokens.hash(token)))
                .map(Booking::getId)
                .contains(booking.getId());
        assertThat(bookings.findByCancelTokenHash(token)).isEmpty();
    }

    @Test
    void preparingTheReminderAgainReplacesTheCancelToken() {
        Booking booking = bookAt(LOCAL_NOW.plusHours(23), "nikos@example.com");
        sender.failFor(booking.getId());
        scheduler.sendDueReminders();
        String failedToken = sender.firstAttemptedToken();

        sender.recover();
        scheduler.sendDueReminders();

        String sentToken = sender.firstSentToken();
        assertThat(sentToken).isNotEqualTo(failedToken);
        em.flush();
        em.clear();
        assertThat(bookings.findByCancelTokenHash(CancelTokens.hash(failedToken))).isEmpty();
        assertThat(bookings.findByCancelTokenHash(CancelTokens.hash(sentToken))).isPresent();
    }

    private void runTimes(int runs) {
        for (int run = 0; run < runs; run++) {
            scheduler.sendDueReminders();
        }
    }

    private Booking bookAt(LocalDateTime start, String email) {
        Booking booking = em.persist(new Booking(shop.haircut(), nikos,
                new BookingContact("Nikos P", email), start, NOW));
        em.flush();
        return booking;
    }

    // Reads the row again, so the test checks what was written, not the cached object.
    private Booking reloaded(Booking booking) {
        em.flush();
        em.clear();
        return bookings.findById(booking.getId()).orElseThrow();
    }

    /** Records every attempt and fails, like a mail server, for chosen ids. */
    private static final class RecordingSender implements NotificationSender {

        private final List<ReminderMessage> sent = new ArrayList<>();
        private final Set<Long> failingIds = new HashSet<>();
        private final Set<Long> rejectedIds = new HashSet<>();
        private final List<String> attemptedTokens = new ArrayList<>();

        @Override
        public void sendReminder(ReminderMessage reminder) {
            attemptedTokens.add(reminder.cancelToken());
            String failure = "Reminder for booking " + reminder.bookingId() + " failed";
            if (rejectedIds.contains(reminder.bookingId())) {
                throw NotificationFailedException.permanent(failure,
                        new IllegalStateException("550 no such user"));
            }
            if (failingIds.contains(reminder.bookingId())) {
                throw NotificationFailedException.temporary(failure,
                        new IllegalStateException("mail server unavailable"));
            }
            sent.add(reminder);
        }

        void failFor(long bookingId) {
            failingIds.add(bookingId);
        }

        void rejectAddressOf(long bookingId) {
            rejectedIds.add(bookingId);
        }

        int attempts() {
            return attemptedTokens.size();
        }

        void recover() {
            failingIds.clear();
        }

        String firstSentToken() {
            return sent.getFirst().cancelToken();
        }

        String firstAttemptedToken() {
            return attemptedTokens.getFirst();
        }

        List<Long> sentIds() {
            return sent.stream().map(ReminderMessage::bookingId).toList();
        }
    }
}
