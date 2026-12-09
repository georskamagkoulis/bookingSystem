package gr.skam.booking.dto;

import java.time.LocalDateTime;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingStatus;

/**
 * A booking as returned to the customer who made it.
 *
 * <p>Carries no personal data: the customer already knows their own name and phone,
 * and anything not sent cannot leak.
 *
 * @param id the booking id
 * @param serviceOfferingId the booked offering
 * @param startsAt the start in the shop's local time
 * @param endsAt the end in the shop's local time, exclusive
 * @param status whether the booking holds its slot
 */
public record BookingResponse(long id, long serviceOfferingId, LocalDateTime startsAt,
        LocalDateTime endsAt, BookingStatus status) {

    /**
     * Copies the public fields of a saved booking.
     *
     * @param booking the booking to describe; must be saved, so that it has an id
     * @return the response body for that booking
     */
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getServiceOfferingId(),
                booking.getStartsAt(), booking.getEndsAt(), booking.getStatus());
    }
}
