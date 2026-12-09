package gr.skam.booking.dto;

import java.time.LocalDateTime;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingStatus;

/**
 * A booking as the shop's owner sees it, with the customer's contact details.
 *
 * <p>Only owner endpoints return it; the public API uses {@link BookingResponse}, which
 * carries no personal data.
 *
 * @param id the booking id
 * @param startsAt the start in the shop's local time
 * @param endsAt the end in the shop's local time, exclusive
 * @param status whether the booking holds its slot
 * @param serviceName the name of the booked offering
 * @param customerName the customer's full name
 * @param customerPhone the customer's phone
 * @param customerEmail the customer's email
 */
public record OwnerBookingResponse(long id, LocalDateTime startsAt, LocalDateTime endsAt,
        BookingStatus status, String serviceName, String customerName, String customerPhone,
        String customerEmail) {

    /**
     * Copies a saved booking; must run inside a transaction, because it reads the lazy
     * customer and offering.
     *
     * @param booking the booking to describe; must be saved
     * @return the response body for that booking
     */
    public static OwnerBookingResponse from(Booking booking) {
        return new OwnerBookingResponse(booking.getId(), booking.getStartsAt(),
                booking.getEndsAt(), booking.getStatus(), booking.getServiceName(),
                booking.getCustomerName(), booking.getCustomerPhone(),
                booking.getCustomerEmail());
    }
}
