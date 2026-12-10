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
 * A person who books appointments at one business.
 *
 * <p>Customers are stored per business, not shared between shops: the same person
 * booking at two shops is two rows. Each shop only ever sees its own customers, which
 * keeps personal data separated (GDPR). Within one business the phone number is unique,
 * so a returning customer is recognised by phone.
 *
 * <p>The name and email stored here are the ones given at the customer's first booking.
 * They are never shown or used for contact: anyone can type any phone number, so each
 * {@link Booking} keeps its own {@link BookingContact} instead.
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

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 254)
    private String email;

    /** Required by JPA, which instantiates entities through reflection. */
    protected Customer() {
    }

    /**
     * Creates a customer of a business that is not yet saved.
     *
     * @param business the business the customer books at; must not be {@code null}
     * @param fullName the name given at the first booking; must not be {@code null}
     * @param phone the customer's phone, unique within the business; must not be
     *              {@code null}
     * @param email the email given at the first booking; must not be {@code null}
     * @throws NullPointerException if any argument is {@code null}
     */
    public Customer(Business business, String fullName, String phone, String email) {
        this.business = Objects.requireNonNull(business, "business");
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.phone = Objects.requireNonNull(phone, "phone");
        this.email = Objects.requireNonNull(email, "email");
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

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }
}
