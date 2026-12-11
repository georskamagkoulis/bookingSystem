package gr.skam.booking.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import gr.skam.booking.dto.OwnerBookingResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultOwnerBookingService implements OwnerBookingService {

    private final BookingRepository bookings;
    private final Clock clock;

    DefaultOwnerBookingService(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OwnerBookingResponse> bookingsOn(long businessId, LocalDate date) {
        return bookings.findAllStartingBetween(businessId, date.atStartOfDay(),
                        date.plusDays(1).atStartOfDay())
                .stream()
                .map(OwnerBookingResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public OwnerBookingResponse cancel(long businessId, long bookingId) {
        Booking booking = bookings.findByIdAndBusinessId(bookingId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!booking.cancelUnlessStarted(LocalDateTime.now(clock))) {
            throw new InvalidBookingException(
                    "An appointment that has already started cannot be cancelled");
        }
        // Flushes the new status, then kills the customer's cancel link as well. The
        // booking is detached afterwards; its customer and offering are already loaded.
        bookings.forgetCancelToken(booking.getId());
        return OwnerBookingResponse.from(booking);
    }
}
