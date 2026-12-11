package gr.skam.booking.service;

import java.time.LocalDate;
import java.util.List;

import gr.skam.booking.dto.OwnerBookingResponse;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;

/**
 * The bookings of one business, as its logged-in owner manages them.
 *
 * <p>Every method takes the business id first, and that id must come from the owner's
 * checked token, never from the request. No method accepts a booking id alone, so a
 * query without the business can never be written by mistake.
 */
public interface OwnerBookingService {

    /**
     * Lists the bookings of one day, cancelled ones included.
     *
     * @param businessId the owner's business, from the token
     * @param date the day in the shop's local time
     * @return the bookings that start on that day, sorted by start time; empty if none
     */
    List<OwnerBookingResponse> bookingsOn(long businessId, LocalDate date);

    /**
     * Cancels a booking and frees its slot.
     *
     * <p>The customer's cancel link stops working as well. Cancelling an already
     * cancelled booking changes nothing and answers the same.
     *
     * @param businessId the owner's business, from the token
     * @param bookingId the booking to cancel
     * @return the booking after the change
     * @throws ResourceNotFoundException if the booking does not exist or belongs to
     *         another business; both cases give the same answer
     * @throws InvalidBookingException if the appointment has already started
     */
    OwnerBookingResponse cancel(long businessId, long bookingId);
}
