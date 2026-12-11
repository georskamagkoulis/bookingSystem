package gr.skam.booking.controller;

import java.time.LocalDateTime;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.dto.CancellationResponse;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.CustomerCancellationService;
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
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Web-layer tests of the cancel link endpoints: token only in the body, no login, POST
 * only, statuses and CORS.
 */
@WebMvcTest(CancellationController.class)
@MockitoBean(types = {CustomerCancellationService.class, OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
@TestPropertySource(properties = "booking.cors.allowed-origins=" + CancellationApiTest.PAGE)
class CancellationApiTest {

    static final String PAGE = "https://shop.example";
    private static final String TOKEN = "Zm9yLXRlc3RzLW9ubHktbm90LWEtcmVhbC10b2tlbiE";
    private static final String BODY = "{\"token\": \"" + TOKEN + "\"}";
    private static final String LOOKUP_URL = "/api/public/cancellations/lookup";
    private static final String CANCEL_URL = "/api/public/cancellations/cancel";
    private static final LocalDateTime START = LocalDateTime.parse("2026-03-09T10:00:00");

    private final MockMvcTester mvc;
    private final CustomerCancellationService cancellations;

    CancellationApiTest(MockMvcTester mvc, CustomerCancellationService cancellations) {
        this.mvc = mvc;
        this.cancellations = cancellations;
    }

    @Test
    void lookupShowsTheBookingWithoutLoginAndDoesNotCancel() {
        given(cancellations.find(TOKEN)).willReturn(summary(BookingStatus.CONFIRMED));

        MvcTestResult result = post(LOOKUP_URL, BODY);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.shopName").isEqualTo("Kostas Barber");
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("CONFIRMED");
        verify(cancellations, never()).cancel(TOKEN);
    }

    @Test
    void cancelCancelsWithoutLogin() {
        given(cancellations.cancel(TOKEN)).willReturn(summary(BookingStatus.CANCELLED));

        MvcTestResult result = post(CANCEL_URL, BODY);

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("CANCELLED");
    }

    @Test
    void tokenThatOpensNothingIs404() {
        given(cancellations.cancel(TOKEN))
                .willThrow(new ResourceNotFoundException("Booking not found"));

        MvcTestResult result = post(CANCEL_URL, BODY);

        assertThat(result).hasStatus(404);
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Booking not found");
    }

    @Test
    void valueThatCannotBeATokenIs400WithoutReachingTheService() {
        MvcTestResult malformed = post(LOOKUP_URL, "{\"token\": \"" + TOKEN + "A\"}");

        assertThat(malformed).hasStatus(400);
        assertThat(malformed).bodyJson().extractingPath("$.errors.token")
                .isEqualTo("must be a cancel token");
        assertThat(post(CANCEL_URL, "{}")).hasStatus(400);
        assertThat(post(CANCEL_URL, "")).hasStatus(400);
        verifyNoInteractions(cancellations);
    }

    @Test
    void getAndTokensInTheUrlAreRefused() {
        assertThat(mvc.get().uri(LOOKUP_URL).exchange()).hasStatus(401);
        assertThat(mvc.get().uri("/api/public/cancellations/" + TOKEN).exchange())
                .hasStatus(401);
        assertThat(post("/api/public/cancellations/" + TOKEN, BODY)).hasStatus(401);
        verifyNoInteractions(cancellations);
    }

    @Test
    void theCancelPageMayPostFromTheBrowserButNotGet() {
        MvcTestResult post = preflight("POST");

        assertThat(post).hasStatusOk();
        assertThat(post).headers().hasValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, PAGE);
        assertThat(preflight("GET")).hasStatus(403);
    }

    private MvcTestResult post(String url, String json) {
        return mvc.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult preflight(String method) {
        return mvc.options().uri(CANCEL_URL)
                .header(HttpHeaders.ORIGIN, PAGE)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.CONTENT_TYPE)
                .exchange();
    }

    private static CancellationResponse summary(BookingStatus status) {
        return new CancellationResponse("Kostas Barber", "Haircut", START, status);
    }
}
