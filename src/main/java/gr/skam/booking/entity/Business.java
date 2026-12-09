package gr.skam.booking.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A shop that takes bookings, such as one barbershop.
 *
 * <p>Every other entity belongs to exactly one business, which keeps the data of
 * different shops apart. The {@code slug} is the public, URL-friendly identifier
 * that the shop's booking page uses, for example {@code "kostas-barber"}.
 */
@Entity
@Table(name = "business")
public class Business {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(nullable = false, length = 20)
    private String phone;

    /** Required by JPA, which instantiates entities through reflection. */
    protected Business() {
    }

    /**
     * Creates a business that is not yet saved.
     *
     * @param name the display name of the shop; must not be {@code null}
     * @param slug the unique URL identifier of the shop; must not be {@code null}
     * @param phone the shop's contact phone, shown to customers; must not be {@code null}
     * @throws NullPointerException if any argument is {@code null}
     */
    public Business(String name, String slug, String phone) {
        this.name = Objects.requireNonNull(name, "name");
        this.slug = Objects.requireNonNull(slug, "slug");
        this.phone = Objects.requireNonNull(phone, "phone");
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getPhone() {
        return phone;
    }
}
