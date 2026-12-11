package gr.skam.booking.service;

import java.time.LocalDate;

import gr.skam.booking.dto.AvailableSlotsResponse;
import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.BookingLimitExceededException;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;

/**
 * The schedule of a business: which times are free, and booking one of them.
 *
 * <p>A business has one appointment at a time: bookings may not overlap any confirmed
 * booking of the same business, whatever the offering. Times are local to the shop.
 *
 * <p>Bookings open 90 days ahead: the last bookable day is today plus 90 days, in the
 * shop's calendar. Later dates are rejected, which also keeps absurd dates such as year
 * 9999 out of the date arithmetic and the database.
 */
public interface BookingService {

    /**
     * Lists the free start times of an offering on one day.
     *
     * <p>Candidate times start at each opening period's start and repeat every 15
     * minutes. A time is free when the whole appointment fits inside the period, it is
     * still in the future, and it overlaps no confirmed booking. The result is a
     * snapshot: a time may be taken by someone else before the customer books it.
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
     * Books an appointment for a customer of a business.
     *
     * <p>A customer is recognised by phone, normalized first (Greek numbers get {@code +30},
     * {@code 00} becomes {@code +}), so {@code 6912345678} and {@code +306912345678} are
     * the same customer. A new phone creates a new customer, a known phone reuses the
     * stored customer. The request's name and email are stored on the
     * booking itself, so the owner's view and this booking's reminder use exactly what
     * was submitted with it, and no later booking with the same phone can change them.
     * Bookings of the same business are made one after the other, so two requests for
     * the same slot cannot both succeed.
     *
     * <p>One phone may hold at most 2 confirmed bookings at the business that have not
     * started yet. Cancelled and past bookings, and bookings at other businesses, do not
     * count.
     *
     * @param slug the URL identifier of the business
     * @param request the validated booking request
     * @return the confirmed booking
     * @throws ResourceNotFoundException if the business does not exist, or the offering
     *         does not exist, is inactive or belongs to another business
     * @throws InvalidBookingException if the start is not in the future, falls after the
     *         last bookable day, or the appointment does not fit inside one opening
     *         period of that day
     * @throws BookingConflictException if the slot overlaps a confirmed booking
     * @throws BookingLimitExceededException if the phone already holds the maximum number
     *         of upcoming bookings at this business
     */
    BookingResponse book(String slug, BookingRequest request);
}
