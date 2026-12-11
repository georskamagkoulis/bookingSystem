package gr.skam.booking.service;

import java.time.Clock;
import java.time.LocalDateTime;

import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.BookingLimitExceededException;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.repository.BookingRepository;
import gr.skam.booking.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultBookingService implements BookingService {

    /**
     * How many confirmed, not yet started bookings one phone may hold at one shop. Stops a
     * single person (or a script typing one number) from blocking a whole day.
     */
    private static final int MAX_UPCOMING_BOOKINGS_PER_PHONE = 2;

    private final ShopLookup shop;
    private final BookingRepository bookings;
    private final CustomerRepository customers;
    private final BookingHorizon horizon;
    private final Clock clock;

    DefaultBookingService(ShopLookup shop, BookingRepository bookings,
            CustomerRepository customers, BookingHorizon horizon, Clock clock) {
        this.shop = shop;
        this.bookings = bookings;
        this.customers = customers;
        this.horizon = horizon;
        this.clock = clock;
    }

    @Override
    @Transactional
    public BookingResponse book(String slug, BookingRequest request) {
        // Lock first: a concurrent booking for this business waits here until we commit,
        // so the overlap check below cannot be outdated by the time we insert.
        Business business = shop.lockedBusiness(slug);
        ServiceOffering offering = shop.activeOffering(business, request.serviceOfferingId());
        LocalDateTime start = request.startsAt();
        // Before any date arithmetic, so a start near LocalDateTime.MAX or MIN is rejected
        // with 422 instead of overflowing into a 500.
        horizon.requireBookableStart(start);
        LocalDateTime end = start.plusMinutes(offering.getDurationMinutes());

        requireOpen(business, start, end);
        requireFree(business, start, end);
        // Normalized once, so "6912345678" and "+306912345678" are one customer for both
        // the limit and the lookup.
        String phone = PhoneNumbers.canonical(request.phone());
        // Still under the business lock: two concurrent requests with the same phone are
        // counted one after the other, so they cannot both slip under the limit.
        requireBelowBookingLimit(business, phone);

        Customer customer = findOrCreateCustomer(business, phone);
        BookingContact contact = new BookingContact(request.fullName(), request.email());
        Booking booking = bookings.save(new Booking(offering, customer, contact, start,
                clock.instant()));
        return BookingResponse.from(booking);
    }

    private void requireOpen(Business business, LocalDateTime start, LocalDateTime end) {
        boolean fits = shop.openingPeriods(business, start.getDayOfWeek()).stream()
                .anyMatch(period -> period.fits(start, end));
        if (!fits) {
            throw new InvalidBookingException(
                    "The appointment must fit inside the opening hours");
        }
    }

    private void requireFree(Business business, LocalDateTime start, LocalDateTime end) {
        if (!bookings.findConfirmedOverlapping(business.getId(), start, end).isEmpty()) {
            throw new BookingConflictException("This time slot is no longer available");
        }
    }

    private void requireBelowBookingLimit(Business business, String phone) {
        long upcoming = bookings.countConfirmedByPhoneStartingAfter(business.getId(), phone,
                LocalDateTime.now(clock));
        if (upcoming >= MAX_UPCOMING_BOOKINGS_PER_PHONE) {
            // Deliberately vague: a precise message would tell anyone who types a number
            // that this phone already has bookings at the shop.
            throw new BookingLimitExceededException(
                    "This booking cannot be completed online; please call the shop");
        }
    }

    // The phone is all a customer row holds; name and email stay on the booking.
    private Customer findOrCreateCustomer(Business business, String phone) {
        return customers.findByBusinessIdAndPhone(business.getId(), phone)
                .orElseGet(() -> customers.save(new Customer(business, phone)));
    }
}
