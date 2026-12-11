package gr.skam.booking.controller;

import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoint that books an appointment at a business.
 *
 * <p>The free times to choose from are listed by {@link SlotController}.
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
