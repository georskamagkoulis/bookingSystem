package gr.skam.booking;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.OwnerAccountService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The owner's whole path through the real application: login with a real BCrypt hash,
 * the real token encoder and decoder, the database check of the account, and the
 * business boundary between two shops.
 *
 * <p>Each test runs in a transaction that is rolled back, and MockMvc runs in the test's
 * thread, so the requests see the rows saved in {@link #saveTwoShops()}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OwnerFlowIntegrationTest {

    /** Monday 2 March 2026, 10:05 in Athens. */
    private static final Instant NOW = Instant.parse("2026-03-02T08:05:00Z");
    private static final LocalDateTime NEXT_MONDAY_10 = LocalDateTime.of(2026, 3, 9, 10, 0);
    private static final String DAY_URL = "/api/owner/bookings?date=2026-03-09";
    private static final String EMAIL = "owner@barber.test";
    private static final String PASSWORD = "correct horse battery";
    private static final BookingContact LATE_CONTACT =
            new BookingContact("Nikos Barber-Client", "barber@client.test");

    @TestBean(name = "clock", methodName = "fixedClock")
    private Clock clock;

    private final MockMvcTester mvc;
    private final OwnerAccountService ownerAccounts;
    // Test data is written through the shared EntityManager, which joins the test's
    // transaction exactly like a repository's save() would.
    private final EntityManager entityManager;
    private final OwnerAccountRepository accounts;

    private Booking barberBooking;
    private Booking salonBooking;

    OwnerFlowIntegrationTest(MockMvcTester mvc, OwnerAccountService ownerAccounts,
            EntityManager entityManager, OwnerAccountRepository accounts) {
        this.mvc = mvc;
        this.ownerAccounts = ownerAccounts;
        this.entityManager = entityManager;
        this.accounts = accounts;
    }

    /** Replaces the application's {@code clock} bean for this test class. */
    static Clock fixedClock() {
        return Clock.fixed(NOW, ZoneId.of("Europe/Athens"));
    }

    @BeforeEach
    void saveTwoShops() {
        barberBooking = saveShopWithBooking("barber", "Nikos Barber-Client");
        salonBooking = saveShopWithBooking("salon", "Maria Salon-Client");
        ownerAccounts.createOwner("barber", EMAIL, PASSWORD);
    }

    @Test
    void loginGivesATokenWithIdsOnlyThatExpiresAfterTwoHours() {
        MvcTestResult result = login("OWNER@Barber.test", PASSWORD);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.expiresAt")
                .isEqualTo("2026-03-02T10:05:00Z");
        String token = tokenFrom(result);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]),
                StandardCharsets.UTF_8);
        assertThat(payload).contains("\"scope\":\"owner\"").doesNotContain("@");
    }

    @Test
    void unknownEmailAndWrongPasswordGetTheSameAnswer() {
        MvcTestResult unknown = login("nobody@barber.test", PASSWORD);
        MvcTestResult wrong = login(EMAIL, "wrong password!!");

        assertThat(unknown).hasStatus(401);
        assertThat(wrong).hasStatus(401);
        assertThat(unknown.getResponse().getContentAsByteArray())
                .isEqualTo(wrong.getResponse().getContentAsByteArray());
    }

    @Test
    void passwordLongerThanBcryptAllowsIs401Not500() {
        // 40 Greek letters: 40 characters, but 80 bytes in UTF-8.
        MvcTestResult result = login(EMAIL, "α".repeat(40));

        assertThat(result).hasStatus(401);
    }

    @Test
    void disabledAccountCannotLogInAndItsTokenStopsWorking() {
        String token = tokenFrom(login(EMAIL, PASSWORD));
        accounts.findByEmail(EMAIL).orElseThrow().disable();

        assertThat(login(EMAIL, PASSWORD)).hasStatus(401);
        assertThat(ownerGet(DAY_URL, token)).hasStatus(401);
    }

    @Test
    void revokedTokenStopsWorkingBeforeItExpires() {
        String token = tokenFrom(login(EMAIL, PASSWORD));
        accounts.findByEmail(EMAIL).orElseThrow().revokeTokens(NOW.plusSeconds(1));

        assertThat(ownerGet(DAY_URL, token)).hasStatus(401);
    }

    @Test
    void ownerSeesOnlyTheirOwnShopsBookingsWithContactDetails() {
        MvcTestResult result = ownerGet(DAY_URL, tokenFrom(login(EMAIL, PASSWORD)));

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.length()").isEqualTo(1);
        assertThat(result).bodyJson().extractingPath("$[0].customerName")
                .isEqualTo("Nikos Barber-Client");
        assertThat(result).bodyJson().extractingPath("$[0].serviceName").isEqualTo("Haircut");
    }

    @Test
    void anotherShopsBookingLooksExactlyLikeAMissingOne() {
        String token = tokenFrom(login(EMAIL, PASSWORD));

        MvcTestResult otherShop = cancel(salonBooking.getId(), token);
        MvcTestResult missing = cancel(999_999L, token);

        assertThat(otherShop).hasStatus(404);
        assertThat(otherShop.getResponse().getContentAsByteArray())
                .isEqualTo(missing.getResponse().getContentAsByteArray());
        assertThat(entityManager.find(Booking.class, salonBooking.getId()))
                .as("the other shop's booking still exists")
                .isNotNull()
                .returns(true, Booking::isActive);
    }

    @Test
    void cancellingTwiceGivesTheSameAnswer() {
        String token = tokenFrom(login(EMAIL, PASSWORD));

        MvcTestResult first = cancel(barberBooking.getId(), token);
        MvcTestResult second = cancel(barberBooking.getId(), token);

        assertThat(first).hasStatusOk();
        assertThat(first).bodyJson().extractingPath("$.status").isEqualTo("CANCELLED");
        assertThat(second).hasStatusOk();
        assertThat(second).bodyJson().extractingPath("$.status").isEqualTo("CANCELLED");
    }

    @Test
    void appointmentThatAlreadyStartedCannotBeCancelled() {
        Booking started = persistBarberBookingAt(LocalDateTime.of(2026, 3, 2, 10, 0));

        MvcTestResult result = cancel(started.getId(), tokenFrom(login(EMAIL, PASSWORD)));

        assertThat(result).hasStatus(422);
    }

    @Test
    void appointmentStartingExactlyNowCannotBeCancelled() {
        // NOW is 10:05 in Athens.
        Booking startingNow = persistBarberBookingAt(LocalDateTime.of(2026, 3, 2, 10, 5));

        assertThat(cancel(startingNow.getId(), tokenFrom(login(EMAIL, PASSWORD))))
                .hasStatus(422);
    }

    @Test
    void createOwnerChecksPasswordEmailAndShop() {
        String salonEmail = "a@salon.test";
        assertThatThrownBy(() -> ownerAccounts.createOwner("salon", salonEmail, "too short"))
                .isInstanceOf(IllegalArgumentException.class);
        // 37 Greek letters are 74 bytes: more than BCrypt can use.
        String tooLong = "β".repeat(37);
        assertThatThrownBy(() -> ownerAccounts.createOwner("salon", salonEmail, tooLong))
                .isInstanceOf(IllegalArgumentException.class);
        String takenEmail = " Owner@BARBER.test";
        assertThatThrownBy(() -> ownerAccounts.createOwner("salon", takenEmail, PASSWORD))
                .hasMessage("This email already has an account");
        assertThatThrownBy(() -> ownerAccounts.createOwner("no-such-shop", salonEmail, PASSWORD))
                .hasMessage("Business not found");
    }

    private Booking saveShopWithBooking(String slug, String customerName) {
        Business shop = persist(new Business(slug, slug, "2100000000"));
        ServiceOffering haircut = persist(new ServiceOffering(shop, "Haircut", 30, 1200L));
        String email = slug + "@client.test";
        Customer customer = persist(new Customer(shop, customerName, "6900000000", email));
        return persist(new Booking(haircut, customer,
                new BookingContact(customerName, email), NEXT_MONDAY_10, NOW));
    }

    // A late booking of the barber's customer, for the "too late to cancel" tests.
    private Booking persistBarberBookingAt(LocalDateTime startsAt) {
        ServiceOffering haircut = entityManager.find(ServiceOffering.class,
                barberBooking.getServiceOfferingId());
        return persist(new Booking(haircut, barberBooking.getCustomer(), LATE_CONTACT,
                startsAt, NOW));
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    private MvcTestResult login(String email, String password) {
        return mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}")
                .exchange();
    }

    private MvcTestResult ownerGet(String url, String token) {
        return mvc.get().uri(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange();
    }

    private MvcTestResult cancel(long bookingId, String token) {
        return mvc.post().uri("/api/owner/bookings/{id}/cancel", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange();
    }

    private static String tokenFrom(MvcTestResult login) {
        assertThat(login).hasStatusOk();
        String body = new String(login.getResponse().getContentAsByteArray(),
                StandardCharsets.UTF_8);
        int start = body.indexOf("\"token\":\"") + "\"token\":\"".length();
        return body.substring(start, body.indexOf('"', start));
    }
}
