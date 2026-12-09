package gr.skam.booking.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.dto.BusinessResponse;
import gr.skam.booking.dto.ServiceOfferingResponse;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.BookingService;
import gr.skam.booking.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Web-layer tests: URLs, JSON, validation and the mapping of exceptions to statuses.
 *
 * <p>The services are Mockito mocks, because their rules are tested in the service
 * package; here only the HTTP translation matters.
 */
@WebMvcTest({BookingController.class, CatalogController.class})
@MockitoBean(types = {BookingService.class, CatalogService.class,
        OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
class BookingApiTest {

    private static final String SLUG = "kostas-barber";
    private static final String BOOKINGS_URL = "/api/businesses/kostas-barber/bookings";
    private static final LocalDateTime START = LocalDateTime.parse("2026-03-09T10:00:00");
    private static final String VALID_BODY = """
            {"serviceOfferingId": 1, "startsAt": "2026-03-09T10:00:00",
             "fullName": "Nikos P", "phone": "6912345678", "email": "nikos@example.com"}
            """;

    private final MockMvcTester mvc;
    private final BookingService bookingService;
    private final CatalogService catalog;

    BookingApiTest(MockMvcTester mvc, BookingService bookingService, CatalogService catalog) {
        this.mvc = mvc;
        this.bookingService = bookingService;
        this.catalog = catalog;
    }

    @Test
    void createsBookingWithStatus201() {
        given(bookingService.book(eq(SLUG), any(BookingRequest.class))).willReturn(
                new BookingResponse(7L, 1L, START, START.plusMinutes(30),
                        BookingStatus.CONFIRMED));

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.id").isEqualTo(7);
        assertThat(result).bodyJson().extractingPath("$.endsAt")
                .isEqualTo("2026-03-09T10:30:00");
    }

    @Test
    void rejectsInvalidFieldsWith400AndOneMessagePerField() {
        MvcTestResult result = post("""
                {"serviceOfferingId": 1, "startsAt": "2026-03-09T10:00:00",
                 "fullName": " ", "phone": "12ab", "email": "not-an-email"}
                """);

        assertThat(result).hasStatus(400);
        assertThat(result).bodyJson().extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys("fullName", "phone", "email");
        verifyNoInteractions(bookingService);
    }

    @Test
    void rejectsMalformedJsonWith400() {
        MvcTestResult result = post("{\"startsAt\": \"tomorrow\"}");

        assertThat(result).hasStatus(400);
        verifyNoInteractions(bookingService);
    }

    @Test
    void mapsTakenSlotTo409() {
        given(bookingService.book(eq(SLUG), any(BookingRequest.class)))
                .willThrow(new BookingConflictException("This time slot is no longer available"));

        MvcTestResult result = post(VALID_BODY);

        assertThat(result).hasStatus(409);
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo("This time slot is no longer available");
    }

    @Test
    void mapsBrokenSchedulingRuleTo422() {
        given(bookingService.book(eq(SLUG), any(BookingRequest.class)))
                .willThrow(new InvalidBookingException("The start time must be in the future"));

        assertThat(post(VALID_BODY)).hasStatus(422);
    }

    @Test
    void mapsUnknownBusinessTo404() {
        given(catalog.business("unknown"))
                .willThrow(new ResourceNotFoundException("Business not found"));

        MvcTestResult result = mvc.get().uri("/api/businesses/unknown").exchange();

        assertThat(result).hasStatus(404);
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo("Business not found");
    }

    @Test
    void returnsBusinessAndOfferings() {
        given(catalog.business(SLUG))
                .willReturn(new BusinessResponse(SLUG, "Kostas Barber", "2101234567"));
        given(catalog.offerings(SLUG))
                .willReturn(List.of(new ServiceOfferingResponse(1L, "Haircut", 30, 1200L)));

        assertThat(mvc.get().uri("/api/businesses/kostas-barber").exchange())
                .bodyJson().extractingPath("$.name").isEqualTo("Kostas Barber");
        assertThat(mvc.get().uri("/api/businesses/kostas-barber/services").exchange())
                .bodyJson().extractingPath("$[0].priceCents").isEqualTo(1200);
    }

    @Test
    void returnsFreeSlotsForTheRequestedDate() {
        LocalDate date = LocalDate.of(2026, 3, 9);
        given(bookingService.availableSlots(SLUG, 1L, date)).willReturn(
                new AvailableSlotsResponse(date, 1L, List.of(LocalTime.of(9, 0))));

        MvcTestResult result = mvc.get()
                .uri("/api/businesses/kostas-barber/services/1/slots?date=2026-03-09")
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.startTimes[0]").isEqualTo("09:00:00");
    }

    @Test
    void requiresTheDateParameterForSlots() {
        MvcTestResult result = mvc.get()
                .uri("/api/businesses/kostas-barber/services/1/slots")
                .exchange();

        assertThat(result).hasStatus(400);
    }

    private MvcTestResult post(String json) {
        return mvc.post()
                .uri(BOOKINGS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }
}
