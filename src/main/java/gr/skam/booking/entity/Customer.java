package gr.skam.booking.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A phone number that has booked at one business.
 *
 * <p>Customers are stored per business, not shared between shops: the same person
 * booking at two shops is two rows. Each shop only ever sees its own customers, which
 * keeps personal data separated (GDPR). Within one business the phone number is unique,
 * so a returning customer is recognised by phone.
 *
 * <p>Holds only the phone, nothing else (GDPR data minimisation): the row exists to
 * recognise the same person across bookings, for example to limit how many open
 * bookings one phone may hold. Names and emails are never stored here, because anyone
 * can type any phone number; each {@link Booking} keeps the details submitted with it
 * in its own {@link BookingContact}.
 */
@Entity
@Table(name = "customer",
        uniqueConstraints = @UniqueConstraint(columnNames = {"business_id", "phone"}))
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(nullable = false, length = 20)
    private String phone;

    /** Required by JPA, which instantiates entities through reflection. */
    protected Customer() {
    }

    /**
     * Creates a customer of a business that is not yet saved.
     *
     * @param business the business the customer books at; must not be {@code null}
     * @param phone the customer's phone in canonical E.164 form (for example
     *              {@code +306912345678}), unique within the business; must not be
     *              {@code null}
     * @throws NullPointerException if any argument is {@code null}
     */
    public Customer(Business business, String phone) {
        this.business = Objects.requireNonNull(business, "business");
        this.phone = Objects.requireNonNull(phone, "phone");
    }

    /**
     * Tells whether this customer belongs to the given business.
     *
     * @param other the business to compare with; must not be {@code null}
     * @return {@code true} if both refer to the same saved business row
     */
    public boolean belongsTo(Business other) {
        return Objects.equals(business.getId(), other.getId());
    }

    public Long getId() {
        return id;
    }

    public String getPhone() {
        return phone;
    }
}
