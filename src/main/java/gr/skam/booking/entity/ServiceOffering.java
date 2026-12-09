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

/**
 * Something a business sells by appointment, such as "Haircut" or "Beard trim".
 *
 * <p>Named {@code ServiceOffering} rather than {@code Service} so that it never clashes
 * with Spring's {@code @Service} annotation in the service layer.
 *
 * <p>Offerings are deactivated instead of deleted, so that past bookings keep pointing
 * at a valid row.
 */
@Entity
@Table(name = "service_offering")
public class ServiceOffering {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: listing offerings must not load the business row each time.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(nullable = false)
    private boolean active;

    /** Required by JPA, which instantiates entities through reflection. */
    protected ServiceOffering() {
    }

    /**
     * Creates an active offering that is not yet saved.
     *
     * @param business the business that sells it; must not be {@code null}
     * @param name the name shown to customers; must not be {@code null}
     * @param durationMinutes how long one appointment lasts, in minutes; must be positive
     * @param priceCents the price in euro cents; must not be negative
     * @throws NullPointerException if {@code business} or {@code name} is {@code null}
     * @throws IllegalArgumentException if the duration is not positive or the price is
     *         negative
     */
    public ServiceOffering(Business business, String name, int durationMinutes,
            long priceCents) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException(
                    "durationMinutes must be positive: " + durationMinutes);
        }
        if (priceCents < 0) {
            throw new IllegalArgumentException("priceCents must not be negative: " + priceCents);
        }
        this.business = Objects.requireNonNull(business, "business");
        this.name = Objects.requireNonNull(name, "name");
        this.durationMinutes = durationMinutes;
        this.priceCents = priceCents;
        this.active = true;
    }

    /** Hides the offering from new bookings; existing bookings are not affected. */
    public void deactivate() {
        active = false;
    }

    /**
     * Tells whether this offering is sold by the given business.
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

    public Business getBusiness() {
        return business;
    }

    public String getName() {
        return name;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public boolean isActive() {
        return active;
    }
}
