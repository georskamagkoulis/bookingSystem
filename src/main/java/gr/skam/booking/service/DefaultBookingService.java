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
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.repository.BookingRepository;
import gr.skam.booking.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultBookingService implements BookingService {

    /** Distance between two candidate start times shown to customers. */
    private static final Duration SLOT_STEP = Duration.ofMinutes(15);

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
        LocalDateTime end = start.plusMinutes(offering.getDurationMinutes());

        requireFuture(start);
        requireOpen(business, start, end);
        requireFree(business, start, end);

        Customer customer = findOrCreateCustomer(business, request);
        Booking booking = bookings.save(new Booking(offering, customer, start,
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

    private Customer findOrCreateCustomer(Business business, BookingRequest request) {
        return customers.findByBusinessIdAndPhone(business.getId(), request.phone())
                .orElseGet(() -> customers.save(new Customer(business, request.fullName(),
                        request.phone(), request.email())));
    }
}
