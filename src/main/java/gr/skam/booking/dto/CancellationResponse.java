package gr.skam.booking.dto;

import java.time.LocalDateTime;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingStatus;

/**
 * A booking as its cancel page shows it, to whoever opens the cancel link.
 *
 * <p>Carries no personal data (no name, phone or email): a forwarded or leaked link
 * shows only which appointment it is about.
 *
 * @param shopName the display name of the shop
 * @param serviceName the booked service
 * @param startsAt the start of the appointment in the shop's local time
 * @param status {@code CANCELLED} once the customer, or the owner, has cancelled it
 */
public record CancellationResponse(String shopName, String serviceName,
        LocalDateTime startsAt, BookingStatus status) {

    /**
     * Copies the public details of a booking; must run inside a transaction, unless the
     * business and offering are already loaded.
     *
     * @param booking the booking the link points to
     * @return the response body for that booking
     */
    public static CancellationResponse from(Booking booking) {
        return new CancellationResponse(booking.getShopName(), booking.getServiceName(),
                booking.getStartsAt(), booking.getStatus());
    }
}
