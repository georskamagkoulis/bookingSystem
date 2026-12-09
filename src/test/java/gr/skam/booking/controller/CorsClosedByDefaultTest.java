package gr.skam.booking.controller;

import java.util.List;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.BookingService;
import gr.skam.booking.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Checks the production default: with no origins configured, no site may call the API.
 *
 * <p>Spring's own CORS defaults allow every origin; this guards against them coming back,
 * for example after a Spring upgrade or a change in {@code SecurityConfig}.
 */
@WebMvcTest({BookingController.class, CatalogController.class})
@MockitoBean(types = {BookingService.class, CatalogService.class,
        OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
@TestPropertySource(properties = "booking.cors.allowed-origins=")
class CorsClosedByDefaultTest {

    private static final String ANY_SITE = "https://shop.example";

    private final MockMvcTester mvc;
    private final CatalogService catalog;

    CorsClosedByDefaultTest(MockMvcTester mvc, CatalogService catalog) {
        this.mvc = mvc;
        this.catalog = catalog;
    }

    @Test
    void preflightFromAnySiteIsRejected() {
        MvcTestResult result = mvc.options()
                .uri("/api/businesses/demo-barber/bookings")
                .header(HttpHeaders.ORIGIN, ANY_SITE)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange();

        assertThat(result).hasStatus(403);
        assertThat(result).headers()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void crossOriginGetCarriesNoAllowOriginHeader() {
        given(catalog.offerings("demo-barber")).willReturn(List.of());

        MvcTestResult result = mvc.get()
                .uri("/api/businesses/demo-barber/services")
                .header(HttpHeaders.ORIGIN, ANY_SITE)
                .exchange();

        assertThat(result).headers()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
