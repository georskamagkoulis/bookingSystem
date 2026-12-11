package gr.skam.booking.service;

import java.time.Clock;
import java.time.LocalDateTime;

import gr.skam.booking.dto.CancellationResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultCustomerCancellationService implements CustomerCancellationService {

    private final BookingRepository bookings;
    private final Clock clock;

    DefaultCustomerCancellationService(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CancellationResponse find(String token) {
        return CancellationResponse.from(cancellableByToken(token));
    }

    @Override
    @Transactional
    public CancellationResponse cancel(String token) {
        Booking booking = cancellableByToken(token);
        booking.cancel();
        // Flushes the new status, then deletes the hash: the link works exactly once.
        bookings.forgetCancelToken(booking.getId());
        // The booking is detached now, but everything the response reads is loaded.
        return CancellationResponse.from(booking);
    }

    // The database is searched by hash, so the comparison never sees the token itself:
    // timing can at most reveal hash prefixes, which do not help to build a token.
    // A started appointment answers like an unknown token, so an old link shows nothing.
    private Booking cancellableByToken(String token) {
        if (!CancelTokens.hasTokenShape(token)) {
            throw notFound();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return bookings.findByCancelTokenHash(CancelTokens.hash(token))
                .filter(booking -> booking.isActive() && !booking.hasStarted(now))
                .orElseThrow(DefaultCustomerCancellationService::notFound);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Booking not found");
    }
}
