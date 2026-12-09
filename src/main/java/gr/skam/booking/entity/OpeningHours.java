package gr.skam.booking.entity;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One period of a weekday during which a business accepts appointments.
 *
 * <p>A day may have several periods, which models the split schedule common in Greek
 * shops (for example 09:00-14:00 and 17:00-21:00). A day without any period is a day
 * the shop is closed. Periods are half-open, {@code [opensAt, closesAt)}, in local time.
 */
@Entity
@Table(name = "opening_hours")
public class OpeningHours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 10)
    private DayOfWeek dayOfWeek;

    @Column(name = "opens_at", nullable = false)
    private LocalTime opensAt;

    @Column(name = "closes_at", nullable = false)
    private LocalTime closesAt;

    /** Required by JPA, which instantiates entities through reflection. */
    protected OpeningHours() {
    }

    /**
     * Creates an opening period that is not yet saved.
     *
     * @param business the business that is open; must not be {@code null}
     * @param dayOfWeek the weekday the period repeats on; must not be {@code null}
     * @param opensAt the first minute of the period; must not be {@code null}
     * @param closesAt the end of the period, exclusive; must be after {@code opensAt},
     *                 so periods never cross midnight
     * @throws NullPointerException if any argument is {@code null}
     * @throws IllegalArgumentException if {@code closesAt} is not after {@code opensAt}
     */
    public OpeningHours(Business business, DayOfWeek dayOfWeek, LocalTime opensAt,
            LocalTime closesAt) {
        this.business = Objects.requireNonNull(business, "business");
        this.dayOfWeek = Objects.requireNonNull(dayOfWeek, "dayOfWeek");
        this.opensAt = Objects.requireNonNull(opensAt, "opensAt");
        this.closesAt = Objects.requireNonNull(closesAt, "closesAt");
        if (!closesAt.isAfter(opensAt)) {
            throw new IllegalArgumentException(
                    "closesAt must be after opensAt: " + opensAt + "-" + closesAt);
        }
    }

    /**
     * Tells whether an appointment fits completely inside this period.
     *
     * <p>Only the time of day is compared; the caller picks the periods of the right
     * weekday. An appointment that ends exactly at closing time fits.
     *
     * @param start the start of the appointment
     * @param end the end of the appointment, exclusive
     * @return {@code true} if {@code [start, end)} lies inside {@code [opensAt, closesAt)}
     *         on a single day
     */
    public boolean fits(LocalDateTime start, LocalDateTime end) {
        return start.toLocalDate().equals(end.toLocalDate())
                && !start.toLocalTime().isBefore(opensAt)
                && !end.toLocalTime().isAfter(closesAt);
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getOpensAt() {
        return opensAt;
    }

    public LocalTime getClosesAt() {
        return closesAt;
    }
}
