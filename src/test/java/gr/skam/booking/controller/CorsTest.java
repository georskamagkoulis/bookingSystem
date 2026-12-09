package gr.skam.booking.controller;

import java.util.List;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.dto.ServiceOfferingResponse;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.BookingService;
import gr.skam.booking.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

/**
 * Checks that browsers may call the API only from the configured booking page origin.
 *
 * <p>A preflight is the {@code OPTIONS} request a browser sends before a cross-origin
 * {@code POST} with a JSON body; if it fails, the browser never sends the real request.
 */
@WebMvcTest({BookingController.class, CatalogController.class})
@MockitoBean(types = {BookingService.class, CatalogService.class,
        OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
@TestPropertySource(properties = "booking.cors.allowed-origins=" + CorsTest.PAGE)
class CorsTest {

    static final String PAGE = "https://shop.example";
    private static final String OTHER_SITE = "https://evil.example";
    private static final String BOOKINGS_URL = "/api/businesses/demo-barber/bookings";
    private static final String SERVICES_URL = "/api/businesses/demo-barber/services";
    private static final String VALID_BODY = """
            {"serviceOfferingId": 1, "startsAt": "2026-03-09T10:00:00",
             "fullName": "Nikos P", "phone": "6912345678", "email": "nikos@example.com"}
            """;

    private final MockMvcTester mvc;
    private final BookingService bookingService;
    private final CatalogService catalog;

    CorsTest(MockMvcTester mvc, BookingService bookingService, CatalogService catalog) {
        this.mvc = mvc;
        this.bookingService = bookingService;
        this.catalog = catalog;
    }

    @Test
    void preflightFromTheBookingPageIsAllowed() {
        MvcTestResult result = preflight(PAGE, "POST");

        assertThat(result).hasStatusOk();
        assertThat(result).headers()
                .hasValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, PAGE)
                .hasValue(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600")
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS);
    }

    @Test
    void preflightFromAnotherSiteIsRejected() {
        MvcTestResult result = preflight(OTHER_SITE, "POST");

        assertThat(result).hasStatus(403);
        assertThat(result).headers()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void preflightForAMethodTheFormDoesNotUseIsRejected() {
        assertThat(preflight(PAGE, "DELETE")).hasStatus(403);
    }

    @Test
    void getFromTheBookingPageCarriesTheAllowOriginHeader() {
        given(catalog.offerings("demo-barber")).willReturn(
                List.of(new ServiceOfferingResponse(1L, "Ανδρικό κούρεμα", 30, 1200L)));

        MvcTestResult result = mvc.get()
                .uri(SERVICES_URL)
                .header(HttpHeaders.ORIGIN, PAGE)
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).headers().hasValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, PAGE);
    }

    @Test
    void getWithoutOriginIsServedWithoutCorsHeaders() {
        given(catalog.offerings("demo-barber")).willReturn(List.of());

        MvcTestResult result = mvc.get()
                .uri(SERVICES_URL)
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).headers()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void conflictAnswerReachesTheBookingPage() {
        // The form must read a 409 to tell the customer the slot is gone; the browser
        // hides any response, error or not, that lacks the allow-origin header.
        given(bookingService.book(eq("demo-barber"), any()))
                .willThrow(new BookingConflictException("This time slot is no longer available"));

        MvcTestResult result = mvc.post()
                .uri(BOOKINGS_URL)
                .header(HttpHeaders.ORIGIN, PAGE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY)
                .exchange();

        assertThat(result).hasStatus(409);
        assertThat(result).headers().hasValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, PAGE);
    }

    @Test
    void ownerEndpointsGetNoCorsUntilThereIsAnOwnerPage() {
        MvcTestResult result = mvc.options().uri("/api/owner/bookings?date=2026-03-09")
                .header(HttpHeaders.ORIGIN, PAGE)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization")
                .exchange();

        assertThat(result).headers().doesNotContainHeader(
                HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    private MvcTestResult preflight(String origin, String method) {
        return mvc.options()
                .uri(BOOKINGS_URL)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.CONTENT_TYPE)
                .exchange();
    }
}
