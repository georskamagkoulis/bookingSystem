package gr.skam.booking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import gr.skam.booking.exception.InvalidBookingException;
import org.springframework.stereotype.Component;

/**
 * Which days and times may be booked at all: from now until 90 days ahead.
 *
 * <p>Shared by booking and availability, so both always agree on the window. Every check
 * runs before any date arithmetic of the caller: it also keeps absurd values (year 9999,
 * {@code LocalDate.MAX}) out of {@code plusDays} calls that would overflow into a 500.
 */
@Component
class BookingHorizon {

    /** How many days after today the last bookable day is. */
    private static final int HORIZON_DAYS = 90;

    private final Clock clock;

    BookingHorizon(Clock clock) {
        this.clock = clock;
    }

    // For a booking: strictly after now, and on or before the last bookable day.
    void requireBookableStart(LocalDateTime start) {
        if (!start.isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("The start time must be in the future");
        }
        requireWithinHorizon(start.toLocalDate(), LocalDate.now(clock));
    }

    // For a list of free times: both days between today and the last bookable day.
    void requireBookableDays(LocalDate first, LocalDate last) {
        // One reading of "today" for every bound, so they cannot straddle midnight.
        LocalDate today = LocalDate.now(clock);
        requireBookableDay(first, today);
        requireBookableDay(last, today);
    }

    private static void requireBookableDay(LocalDate date, LocalDate today) {
        if (date.isBefore(today)) {
            throw new InvalidBookingException("The date must not be in the past");
        }
        requireWithinHorizon(date, today);
    }

    private static void requireWithinHorizon(LocalDate date, LocalDate today) {
        if (date.isAfter(today.plusDays(HORIZON_DAYS))) {
            throw new InvalidBookingException("Bookings open at most " + HORIZON_DAYS
                    + " days ahead");
        }
    }
}
