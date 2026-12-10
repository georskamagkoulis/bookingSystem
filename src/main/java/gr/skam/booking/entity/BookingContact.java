package gr.skam.booking.entity;

import java.util.Objects;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * The contact details given with one booking, stored as columns of the booking row.
 *
 * <p>A snapshot, not a link: every booking keeps the name and email submitted with it.
 * The shared {@link Customer} row only recognises a phone number, so a later booking
 * with the same phone, made by anyone, cannot change where an earlier booking's
 * reminder is sent or what name the owner sees for it.
 */
@Embeddable
public class BookingContact {

    @Column(name = "contact_name", nullable = false, length = 100)
    private String fullName;

    // Nullable: a booking without an email simply gets no email reminder.
    @Column(name = "contact_email", length = 254)
    private String email;

    /** Required by JPA, which instantiates embeddables through reflection. */
    protected BookingContact() {
    }

    /**
     * Creates the contact details of one booking.
     *
     * @param fullName the name as submitted with the booking; must not be {@code null}
     * @param email the address for this booking's reminders, or {@code null} if none was
     *              given
     * @throws NullPointerException if {@code fullName} is {@code null}
     */
    public BookingContact(String fullName, String email) {
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.email = email;
    }

    // Package-private: only Booking reads its contact; everyone else asks the booking.
    String getFullName() {
        return fullName;
    }

    // Empty only for bookings made without an email, e.g. by phone once SMS exists.
    Optional<String> getEmail() {
        return Optional.ofNullable(email);
    }
}
