package gr.skam.booking.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.OpeningHours;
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

    /** Distance between two candidate start times shown to customers. */
    private static final Duration SLOT_STEP = Duration.ofMinutes(15);

    /**
     * How many days after today the last bookable day is. Also keeps absurd dates (year
     * 9999, {@code LocalDate.MAX}) away from the date arithmetic and the database.
     */
    private static final int BOOKING_HORIZON_DAYS = 90;

    /**
     * How many confirmed, not yet started bookings one phone may hold at one shop. Stops a
     * single person (or a script typing one number) from blocking a whole day.
     */
    private static final int MAX_UPCOMING_BOOKINGS_PER_PHONE = 2;

    private final ShopLookup shop;
    private final BookingRepository bookings;
    private final CustomerRepository customers;
    private final Clock clock;

    DefaultBookingService(ShopLookup shop, BookingRepository bookings,
            CustomerRepository customers, Clock clock) {
        this.shop = shop;
        this.bookings = bookings;
        this.customers = customers;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AvailableSlotsResponse availableSlots(String slug, long offeringId,
            LocalDate date) {
        Business business = shop.business(slug);
        ServiceOffering offering = shop.activeOffering(business, offeringId);
        // Before any date arithmetic: plusDays(1) on LocalDate.MAX would throw (500).
        requireBookableDay(date);
        // One query for the whole day; each candidate is then checked in memory.
        List<Booking> dayBookings = bookings.findConfirmedOverlapping(business.getId(),
                date.atStartOfDay(), date.plusDays(1).atStartOfDay());
        LocalDateTime now = LocalDateTime.now(clock);

        List<LocalTime> startTimes = new ArrayList<>();
        for (OpeningHours period : shop.openingPeriods(business, date.getDayOfWeek())) {
            LocalDateTime start = date.atTime(period.getOpensAt());
            LocalDateTime end = start.plusMinutes(offering.getDurationMinutes());
            // fits() also turns false when the end passes midnight, so the loop ends.
            while (period.fits(start, end)) {
                if (start.isAfter(now) && isFree(dayBookings, start, end)) {
                    startTimes.add(start.toLocalTime());
                }
                start = start.plus(SLOT_STEP);
                end = end.plus(SLOT_STEP);
            }
        }
        return new AvailableSlotsResponse(date, offeringId, startTimes);
    }

    @Override
    @Transactional
    public BookingResponse book(String slug, BookingRequest request) {
        // Lock first: a concurrent booking for this business waits here until we commit,
        // so the overlap check below cannot be outdated by the time we insert.
        Business business = shop.lockedBusiness(slug);
        ServiceOffering offering = shop.activeOffering(business, request.serviceOfferingId());
        LocalDateTime start = request.startsAt();
        // Both checks run before any date arithmetic, so a start near LocalDateTime.MAX
        // or MIN is rejected with 422 instead of overflowing into a 500.
        requireFuture(start);
        requireWithinHorizon(start.toLocalDate());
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

    private static boolean isFree(List<Booking> dayBookings, LocalDateTime start,
            LocalDateTime end) {
        return dayBookings.stream().noneMatch(booking -> booking.overlaps(start, end));
    }

    private void requireFuture(LocalDateTime start) {
        if (!start.isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("The start time must be in the future");
        }
    }

    private void requireBookableDay(LocalDate date) {
        // One reading of "today" for both bounds, so they cannot straddle midnight.
        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today)) {
            throw new InvalidBookingException("The date must not be in the past");
        }
        requireWithinHorizon(date, today);
    }

    private void requireWithinHorizon(LocalDate date) {
        requireWithinHorizon(date, LocalDate.now(clock));
    }

    private static void requireWithinHorizon(LocalDate date, LocalDate today) {
        LocalDate lastBookableDay = today.plusDays(BOOKING_HORIZON_DAYS);
        if (date.isAfter(lastBookableDay)) {
            throw new InvalidBookingException("Bookings open at most " + BOOKING_HORIZON_DAYS
                    + " days ahead");
        }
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
