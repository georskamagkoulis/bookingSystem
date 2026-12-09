package gr.skam.booking.controller;

import java.time.LocalDate;
import java.util.List;

import gr.skam.booking.config.OwnerPrincipal;
import gr.skam.booking.dto.OwnerBookingResponse;
import gr.skam.booking.service.OwnerBookingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in owner's view of their shop's bookings.
 *
 * <p>The business always comes from the checked token ({@link OwnerPrincipal}), so the
 * URLs contain no business id or slug that a caller could change.
 */
@RestController
@RequestMapping("/api/owner/bookings")
class OwnerBookingController {

    private final OwnerBookingService ownerBookings;

    OwnerBookingController(OwnerBookingService ownerBookings) {
        this.ownerBookings = ownerBookings;
    }

    /**
     * Lists one day's bookings of the owner's shop.
     *
     * @param owner the logged-in owner
     * @param date the day in ISO format, for example {@code 2026-03-02}
     * @return the bookings of that day, cancelled ones included
     */
    @GetMapping
    List<OwnerBookingResponse> bookingsOn(@AuthenticationPrincipal OwnerPrincipal owner,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ownerBookings.bookingsOn(owner.businessId(), date);
    }

    /**
     * Cancels a booking of the owner's shop.
     *
     * @param owner the logged-in owner
     * @param id the booking id
     * @return the cancelled booking; 404 if it is not one of this shop's bookings
     */
    @PostMapping("/{id}/cancel")
    OwnerBookingResponse cancel(@AuthenticationPrincipal OwnerPrincipal owner,
            @PathVariable long id) {
        return ownerBookings.cancel(owner.businessId(), id);
    }
}
