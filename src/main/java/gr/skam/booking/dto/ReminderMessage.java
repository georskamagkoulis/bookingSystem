package gr.skam.booking.dto;

import java.time.LocalDateTime;
import java.util.Objects;

import gr.skam.booking.entity.Booking;

/**
 * Everything a reminder needs, copied out of a booking while its transaction is open.
 *
 * <p>Being a plain record, it can be sent after the transaction has ended without
 * touching lazy entities, so no database connection is held while a mail server answers.
 *
 * @param bookingId the booking the reminder is about; the only value that may be logged
 * @param recipientName the name submitted with the booking
 * @param recipientEmail the email submitted with the booking; never {@code null}
 * @param shopName the display name of the shop
 * @param shopPhone the shop's phone, for cancelling or changing the appointment
 * @param serviceName the booked service
 * @param startsAt the start of the appointment in the shop's local time (Europe/Athens)
 * @param cancelToken the secret of this reminder's cancel link; only its hash is stored,
 *                    and it is never logged
 */
public record ReminderMessage(long bookingId, String recipientName, String recipientEmail,
        String shopName, String shopPhone, String serviceName, LocalDateTime startsAt,
        String cancelToken) {

    /**
     * Checks that no part of the message is missing.
     *
     * @throws NullPointerException if any value is {@code null}
     */
    public ReminderMessage {
        Objects.requireNonNull(recipientName, "recipientName");
        Objects.requireNonNull(recipientEmail, "recipientEmail");
        Objects.requireNonNull(shopName, "shopName");
        Objects.requireNonNull(shopPhone, "shopPhone");
        Objects.requireNonNull(serviceName, "serviceName");
        Objects.requireNonNull(startsAt, "startsAt");
        Objects.requireNonNull(cancelToken, "cancelToken");
    }

    /**
     * Copies the reminder details of a saved booking; must run inside a transaction,
     * because it reads the lazy business and offering.
     *
     * @param booking the booking to remind about; must be saved and have a contact email
     * @param cancelToken the token whose hash was just stored on the booking
     * @return the reminder for that booking
     * @throws IllegalArgumentException if the booking has no contact email
     */
    public static ReminderMessage from(Booking booking, String cancelToken) {
        String email = booking.getContactEmail().orElseThrow(
                () -> new IllegalArgumentException("Booking has no contact email"));
        return new ReminderMessage(booking.getId(), booking.getContactName(), email,
                booking.getShopName(), booking.getShopPhone(), booking.getServiceName(),
                booking.getStartsAt(), cancelToken);
    }

    /**
     * Describes the reminder by booking id only.
     *
     * <p>Replaces the record's generated {@code toString}, which would print the name,
     * email and cancel token into any log line or test failure that mentions the
     * message (GDPR).
     *
     * @return for example {@code "ReminderMessage[bookingId=7]"}
     */
    @Override
    public String toString() {
        return "ReminderMessage[bookingId=" + bookingId + "]";
    }
}
