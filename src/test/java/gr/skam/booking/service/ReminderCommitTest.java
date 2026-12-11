package gr.skam.booking.service;

import java.time.LocalDateTime;
import java.util.List;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.repository.BookingRepository;
import gr.skam.booking.repository.BusinessRepository;
import gr.skam.booking.repository.CustomerRepository;
import gr.skam.booking.repository.ServiceOfferingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that preparing reminders really writes the cancel token hash to the database.
 *
 * <p>{@code @DataJpaTest} normally wraps each test in one transaction that is rolled back,
 * and every service call joins it: a service that forgot to write would still look right,
 * because the test reads the same persistence context. Here the test runs without a
 * transaction ({@code NOT_SUPPORTED}), so {@code dueReminders} gets its own transaction,
 * and the check reads in a new one. Were {@code dueReminders} read-only, Hibernate would
 * not flush the hash and this test would fail. The rows are committed, so they are
 * deleted after the test, to keep the shared database clean for other test classes.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({DefaultReminderService.class, ServiceTestSupport.FixedClockConfig.class,
        ServiceTestSupport.TokenConfig.class})
class ReminderCommitTest {

    /** "Now" as the shop's local time; see {@link ServiceTestSupport#NOW}. */
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.of(2026, 3, 2, 10, 5);

    private final ReminderService reminders;
    private final BusinessRepository businesses;
    private final ServiceOfferingRepository offerings;
    private final CustomerRepository customers;
    private final BookingRepository bookings;

    ReminderCommitTest(ReminderService reminders, BusinessRepository businesses,
            ServiceOfferingRepository offerings, CustomerRepository customers,
            BookingRepository bookings) {
        this.reminders = reminders;
        this.businesses = businesses;
        this.offerings = offerings;
        this.customers = customers;
        this.bookings = bookings;
    }

    @AfterEach
    void deleteCommittedRows() {
        bookings.deleteAllInBatch();
        customers.deleteAllInBatch();
        offerings.deleteAllInBatch();
        businesses.deleteAllInBatch();
    }

    @Test
    void dueRemindersCommitsTheCancelTokenHashInItsOwnTransaction() {
        Business shop = businesses.save(new Business("Commit Barber", "commit-barber",
                "2100000000"));
        ServiceOffering haircut = offerings.save(new ServiceOffering(shop, "Haircut", 30,
                1200L));
        Customer nikos = customers.save(new Customer(shop, "+306912345678"));
        bookings.save(new Booking(haircut, nikos,
                new BookingContact("Nikos P", "nikos@example.com"), LOCAL_NOW.plusHours(23),
                NOW));

        List<String> tokens = reminders.dueReminders()
                .stream()
                .map(ReminderMessage::cancelToken)
                .toList();

        assertThat(tokens).hasSize(1);
        // A new transaction and persistence context: only a committed write is visible.
        assertThat(bookings.findByCancelTokenHash(CancelTokens.hash(tokens.getFirst())))
                .isPresent();
    }
}
