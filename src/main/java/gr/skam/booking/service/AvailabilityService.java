package gr.skam.booking.service;

import java.time.LocalDate;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.SlotCalendarResponse;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;

/**
 * The free start times of a business's offerings, as the booking page shows them.
 *
 * <p>Read-only: booking one of the times is {@link BookingService}'s job. Candidate times
 * start at each opening period's start and repeat every 15 minutes. A time is free when
 * the whole appointment fits inside the period, it is still in the future, and it
 * overlaps no confirmed booking of the business. Every answer is a snapshot: a time may
 * be taken by someone else before the customer books it.
 *
 * <p>Only days from today until the last bookable day (today plus 90 days, in the shop's
 * calendar) can be asked for.
 */
public interface AvailabilityService {

    /**
     * Lists the free start times of an offering on one day.
     *
     * @param slug the URL identifier of the business
     * @param offeringId the offering to book
     * @param date the day, in the shop's local calendar
     * @return the free start times in ascending order
     * @throws ResourceNotFoundException if the business does not exist, or the offering
     *         does not exist, is inactive or belongs to another business
     * @throws InvalidBookingException if the day is before today or after the last
     *         bookable day
     */
    AvailableSlotsResponse availableSlots(String slug, long offeringId, LocalDate date);

    /**
     * Lists the free start times of an offering on each day of a range.
     *
     * <p>Each day follows exactly the rules of {@link #availableSlots}. Every day of the
     * range has an entry, including days when the shop is closed. Both ends are
     * included, so {@code from == to} is one day; a range covers at most 14 days.
     *
     * @param slug the URL identifier of the business
     * @param offeringId the offering to book
     * @param from the first day, in the shop's local calendar
     * @param to the last day, included
     * @return one entry per day, in date order
     * @throws ResourceNotFoundException if the business does not exist, or the offering
     *         does not exist, is inactive or belongs to another business
     * @throws InvalidBookingException if a day is before today or after the last bookable
     *         day, {@code from} is after {@code to}, or the range is longer than 14 days
     */
    SlotCalendarResponse availableSlotsBetween(String slug, long offeringId, LocalDate from,
            LocalDate to);
}
