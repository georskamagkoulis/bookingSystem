package gr.skam.booking.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.DaySlots;
import gr.skam.booking.dto.SlotCalendarResponse;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.AvailabilityService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Web-layer tests of the free-slot endpoints, one day and several days, with a mocked
 * service and the real security rules (no login needed).
 */
@WebMvcTest(SlotController.class)
@MockitoBean(types = {AvailabilityService.class, OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
class SlotApiTest {

    private static final String SLUG = "kostas-barber";
    private static final String SLOTS_URL = "/api/businesses/kostas-barber/services/1/slots";
    private static final LocalDate FROM = LocalDate.of(2026, 3, 9);
    private static final LocalDate TO = LocalDate.of(2026, 3, 10);

    private final MockMvcTester mvc;
    private final AvailabilityService availability;

    SlotApiTest(MockMvcTester mvc, AvailabilityService availability) {
        this.mvc = mvc;
        this.availability = availability;
    }

    @Test
    void returnsFreeSlotsForTheRequestedDate() {
        given(availability.availableSlots(SLUG, 1L, FROM)).willReturn(
                new AvailableSlotsResponse(FROM, 1L, List.of(LocalTime.of(9, 0))));

        MvcTestResult result = get("?date=2026-03-09");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.startTimes[0]").isEqualTo("09:00:00");
    }

    @Test
    void returnsOneEntryPerDayOfARange() {
        given(availability.availableSlotsBetween(SLUG, 1L, FROM, TO)).willReturn(
                new SlotCalendarResponse(1L, List.of(
                        new DaySlots(FROM, List.of(LocalTime.of(9, 0))),
                        new DaySlots(TO, List.of()))));

        MvcTestResult result = get("?from=2026-03-09&to=2026-03-10");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.days[0].date").isEqualTo("2026-03-09");
        assertThat(result).bodyJson().extractingPath("$.days[0].startTimes[0]")
                .isEqualTo("09:00:00");
        assertThat(result).bodyJson().extractingPath("$.days[1].startTimes").asArray()
                .isEmpty();
    }

    @Test
    void mapsBrokenRangeRuleTo422() {
        given(availability.availableSlotsBetween(SLUG, 1L, TO, FROM)).willThrow(
                new InvalidBookingException("The first day must not be after the last day"));

        assertThat(get("?from=2026-03-10&to=2026-03-09")).hasStatus(422);
    }

    @Test
    void requiresTheDateOrBothEndsOfARange() {
        assertThat(get("")).hasStatus(400);
        assertThat(get("?from=2026-03-09")).hasStatus(400);
        assertThat(get("?to=2026-03-09")).hasStatus(400);
        verifyNoInteractions(availability);
    }

    @Test
    void rejectsMalformedDateWith400() {
        assertThat(get("?from=2026-03-09&to=next-week")).hasStatus(400);
        verifyNoInteractions(availability);
    }

    private MvcTestResult get(String query) {
        return mvc.get().uri(SLOTS_URL + query).exchange();
    }
}
