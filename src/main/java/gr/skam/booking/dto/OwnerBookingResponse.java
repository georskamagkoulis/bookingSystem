package gr.skam.booking.dto;

import java.time.LocalDateTime;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.entity.ReminderStatus;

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
 * @param customerName the name submitted with this booking
 * @param customerPhone the customer's phone
 * @param customerEmail the email submitted with this booking, or {@code null} if none
 * @param reminderStatus whether the reminder was sent; {@code UNDELIVERABLE} tells the owner
 *                       to call the customer instead. A booking without an email stays
 *                       {@code PENDING}, because it never gets an email reminder.
 */
public record OwnerBookingResponse(long id, LocalDateTime startsAt, LocalDateTime endsAt,
        BookingStatus status, String serviceName, String customerName, String customerPhone,
        String customerEmail, ReminderStatus reminderStatus) {

    /**
     * Copies a saved booking; must run inside a transaction, because it reads the lazy
     * customer and offering.
     *
     * <p>Name and email come from the booking's own contact snapshot, so a later booking
     * with the same phone cannot change what the owner sees here.
     *
     * @param booking the booking to describe; must be saved
     * @return the response body for that booking
     */
    public static OwnerBookingResponse from(Booking booking) {
        return new OwnerBookingResponse(booking.getId(), booking.getStartsAt(),
                booking.getEndsAt(), booking.getStatus(), booking.getServiceName(),
                booking.getContactName(), booking.getCustomerPhone(),
                booking.getContactEmail().orElse(null), booking.getReminderStatus());
    }
}
