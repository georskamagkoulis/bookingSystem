package gr.skam.booking.controller;

import java.time.LocalDate;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.SlotCalendarResponse;
import gr.skam.booking.service.AvailabilityService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints that list the free start times of an offering.
 *
 * <p>One path, two forms told apart by their query parameters: {@code ?date=} for one
 * day, {@code ?from=&to=} for up to 14 days. With neither {@code date} nor both
 * {@code from} and {@code to}, no mapping matches and the answer is 400.
 */
@RestController
@RequestMapping("/api/businesses/{slug}/services/{offeringId}/slots")
class SlotController {

    private final AvailabilityService availability;

    SlotController(AvailabilityService availability) {
        this.availability = availability;
    }

    /**
     * Lists the free start times of an offering on one day.
     *
     * @param slug the URL identifier of the business
     * @param offeringId the offering to book
     * @param date the day in ISO format, for example {@code 2026-03-02}
     * @return the free start times in ascending order
     */
    @GetMapping(params = "date")
    AvailableSlotsResponse availableSlots(@PathVariable String slug,
            @PathVariable long offeringId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availability.availableSlots(slug, offeringId, date);
    }

    /**
     * Lists the free start times of an offering on each day of a range of at most 14 days.
     *
     * <p>When {@code date} is sent as well, this mapping wins, because it names more
     * parameters; {@code date} is then ignored.
     *
     * @param slug the URL identifier of the business
     * @param offeringId the offering to book
     * @param from the first day in ISO format, for example {@code 2026-03-02}
     * @param to the last day, included
     * @return one entry per day of the range, in date order
     */
    @GetMapping(params = {"from", "to"})
    SlotCalendarResponse availableSlotsBetween(@PathVariable String slug,
            @PathVariable long offeringId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return availability.availableSlotsBetween(slug, offeringId, from, to);
    }
}
