package gr.skam.booking.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.DaySlots;
import gr.skam.booking.dto.SlotCalendarResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultAvailabilityService implements AvailabilityService {

    /** Distance between two candidate start times shown to customers. */
    private static final Duration SLOT_STEP = Duration.ofMinutes(15);

    /** How many days one calendar request may cover; bounds the work per request. */
    private static final int MAX_CALENDAR_DAYS = 14;

    private final ShopLookup shop;
    private final BookingRepository bookings;
    private final BookingHorizon horizon;
    private final Clock clock;

    DefaultAvailabilityService(ShopLookup shop, BookingRepository bookings,
            BookingHorizon horizon, Clock clock) {
        this.shop = shop;
        this.bookings = bookings;
        this.horizon = horizon;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AvailableSlotsResponse availableSlots(String slug, long offeringId,
            LocalDate date) {
        // A one-day range: the same rules and queries as the calendar, written once.
        DaySlots day = slotsBetween(slug, offeringId, date, date).getFirst();
        return new AvailableSlotsResponse(date, offeringId, day.startTimes());
    }

    @Override
    @Transactional(readOnly = true)
    public SlotCalendarResponse availableSlotsBetween(String slug, long offeringId,
            LocalDate from, LocalDate to) {
        return new SlotCalendarResponse(offeringId, slotsBetween(slug, offeringId, from, to));
    }

    // A private helper, not a call to the other public method: that would go through
    // "this", bypass the proxy, and only work because both share the same settings.
    private List<DaySlots> slotsBetween(String slug, long offeringId, LocalDate from,
            LocalDate to) {
        Business business = shop.business(slug);
        ServiceOffering offering = shop.activeOffering(business, offeringId);
        requireValidRange(from, to);
        // Two queries for the whole range, however many days; the rest runs in memory.
        LocalDate end = to.plusDays(1);
        SlotSearch search = new SlotSearch(
                bookings.findConfirmedOverlapping(business.getId(), from.atStartOfDay(),
                        end.atStartOfDay()),
                LocalDateTime.now(clock), Duration.ofMinutes(offering.getDurationMinutes()));
        Map<DayOfWeek, List<OpeningHours>> week = shop.weeklyOpeningPeriods(business);
        return from.datesUntil(end)
                .map(date -> new DaySlots(date, search.freeOn(date,
                        week.getOrDefault(date.getDayOfWeek(), List.of()))))
                .toList();
    }

    private void requireValidRange(LocalDate from, LocalDate to) {
        // First, before any date arithmetic: plusDays(1) on LocalDate.MAX would throw.
        horizon.requireBookableDays(from, to);
        if (from.isAfter(to)) {
            throw new InvalidBookingException("The first day must not be after the last day");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_CALENDAR_DAYS) {
            throw new InvalidBookingException("At most " + MAX_CALENDAR_DAYS
                    + " days can be listed at once");
        }
    }

    /**
     * What one slot calculation needs, fixed once per request: the confirmed bookings of
     * the whole range, the current time and the appointment length.
     */
    private record SlotSearch(List<Booking> booked, LocalDateTime now, Duration length) {

        // Candidates start at each period's start and repeat every SLOT_STEP.
        List<LocalTime> freeOn(LocalDate date, List<OpeningHours> periods) {
            List<LocalTime> startTimes = new ArrayList<>();
            for (OpeningHours period : periods) {
                LocalDateTime start = date.atTime(period.getOpensAt());
                LocalDateTime end = start.plus(length);
                // fits() also turns false when the end passes midnight, so the loop ends.
                while (period.fits(start, end)) {
                    if (start.isAfter(now) && isFree(start, end)) {
                        startTimes.add(start.toLocalTime());
                    }
                    start = start.plus(SLOT_STEP);
                    end = end.plus(SLOT_STEP);
                }
            }
            return startTimes;
        }

        private boolean isFree(LocalDateTime start, LocalDateTime end) {
            return booked.stream().noneMatch(booking -> booking.overlaps(start, end));
        }
    }
}
