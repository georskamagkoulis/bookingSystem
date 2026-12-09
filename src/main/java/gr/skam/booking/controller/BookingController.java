package gr.skam.booking.controller;

import java.time.LocalDate;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints of a business's schedule: free times and new bookings.
 *
 * <p>Only translates between HTTP and {@link BookingService}. Every rule lives in the
 * service; errors become HTTP statuses in {@link ApiExceptionHandler}.
 */
@RestController
@RequestMapping("/api/businesses/{slug}")
class BookingController {

    private final BookingService bookingService;

    BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /**
     * Lists the free start times of an offering on one day.
     *
     * @param slug the URL identifier of the business
     * @param offeringId the offering to book
     * @param date the day in ISO format, for example {@code 2026-03-02}
     * @return the free start times in ascending order
     */
    @GetMapping("/services/{offeringId}/slots")
    AvailableSlotsResponse availableSlots(@PathVariable String slug,
            @PathVariable long offeringId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingService.availableSlots(slug, offeringId, date);
    }

    /**
     * Books an appointment.
     *
     * @param slug the URL identifier of the business
     * @param request the booking; checked by Bean Validation before this method runs
     * @return the confirmed booking, with status 201
     */
    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse book(@PathVariable String slug, @Valid @RequestBody BookingRequest request) {
        return bookingService.book(slug, request);
    }
}
