package gr.skam.booking.entity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One appointment of a customer for a service offering.
 *
 * <p>The slot is the half-open interval {@code [startsAt, endsAt)} in the shop's local
 * time (Europe/Athens). The end time is copied from the offering's duration when the
 * booking is made, so later changes to the duration do not move existing appointments.
 *
 * <p>The name and email submitted with the booking are copied into it as well
 * ({@link BookingContact}): the owner's view and the reminders always use the details
 * of this booking, never the shared {@link Customer} row.
 */
@Entity
@Table(name = "booking",
        indexes = @Index(name = "idx_booking_business_start",
                columnList = "business_id, starts_at"))
public class Booking {

    /**
     * How many attempts a reminder gets when every one fails for a temporary reason; the
     * last failed one gives the reminder up.
     */
    public static final int MAX_REMINDER_ATTEMPTS = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Duplicated from the offering so that "bookings of a shop per day" needs no join.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_offering_id", nullable = false)
    private ServiceOffering serviceOffering;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Embedded
    private BookingContact contact;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Null until the reminder has gone out.
    @Column(name = "reminder_sent_at")
    private Instant reminderSentAt;

    // The scheduler only picks PENDING bookings. Stored by name, like the booking status.
    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_status", nullable = false, length = 20)
    private ReminderStatus reminderStatus;

    // Failed attempts so far; only temporary failures count, a permanent one ends at once.
    @Column(name = "reminder_attempts", nullable = false)
    private int reminderAttempts;

    // SHA-256 (hex) of the customer's cancel token, never the token itself. Unique, so the
    // lookup by hash uses an index and can match at most one booking. Null until the
    // first reminder is prepared.
    @Column(name = "cancel_token_hash", unique = true, length = 64)
    private String cancelTokenHash;

    /** Required by JPA, which instantiates entities through reflection. */
    protected Booking() {
    }

    /**
     * Creates a confirmed booking that is not yet saved.
     *
     * <p>Only checks that the parts fit together. Whether the slot is free or inside
     * opening hours is a business rule of the service layer.
     *
     * @param serviceOffering what is booked; its business becomes the booking's business
     * @param customer who booked; must belong to the same business as the offering
     * @param contact the name and email submitted with this booking
     * @param startsAt the start of the appointment in the shop's local time
     * @param createdAt the instant the booking was made, taken from the injected clock
     * @throws NullPointerException if any argument is {@code null}
     * @throws IllegalArgumentException if the customer belongs to another business
     */
    public Booking(ServiceOffering serviceOffering, Customer customer, BookingContact contact,
            LocalDateTime startsAt, Instant createdAt) {
        this.serviceOffering = Objects.requireNonNull(serviceOffering, "serviceOffering");
        this.customer = Objects.requireNonNull(customer, "customer");
        this.contact = Objects.requireNonNull(contact, "contact");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.business = serviceOffering.getBusiness();
        if (!customer.belongsTo(business)) {
            throw new IllegalArgumentException("customer belongs to another business");
        }
        this.endsAt = startsAt.plusMinutes(serviceOffering.getDurationMinutes());
        this.status = BookingStatus.CONFIRMED;
        this.reminderStatus = ReminderStatus.PENDING;
    }

    /** Frees the slot. Cancelling an already cancelled booking changes nothing. */
    public void cancel() {
        status = BookingStatus.CANCELLED;
    }

    /**
     * Cancels the booking, unless the appointment has already started.
     *
     * <p>An already cancelled booking stays cancelled and counts as success, so repeating
     * a cancel request gives the same answer.
     *
     * @param now the current local time of the shop, from the injected clock
     * @return {@code true} if the booking is cancelled afterwards; {@code false} if it is
     *         still confirmed because its appointment has started
     */
    public boolean cancelUnlessStarted(LocalDateTime now) {
        if (isActive() && hasStarted(now)) {
            return false;
        }
        cancel();
        return true;
    }

    /**
     * Sets the hash of the secret token that lets the customer cancel this booking.
     *
     * <p>Replaces any earlier hash, so only the newest link works; this happens whenever
     * the reminder is prepared again, for example after a failed attempt.
     *
     * @param tokenHash the SHA-256 of the token in lower-case hex; must not be
     *                  {@code null}
     * @throws NullPointerException if {@code tokenHash} is {@code null}
     */
    public void replaceCancelTokenHash(String tokenHash) {
        cancelTokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
    }

    /**
     * Records that the reminder of this booking was sent, so it is never sent again.
     *
     * <p>Only the first call counts: a later call keeps the original instant.
     *
     * @param sentAt when the reminder was handed to the mail server, from the injected
     *               clock; must not be {@code null}
     * @throws NullPointerException if {@code sentAt} is {@code null}
     */
    public void markReminderSent(Instant sentAt) {
        Objects.requireNonNull(sentAt, "sentAt");
        if (reminderSentAt == null) {
            reminderSentAt = sentAt;
        }
        reminderStatus = ReminderStatus.SENT;
    }

    /**
     * Records a reminder attempt that failed for a reason that may go away, such as a mail
     * server that did not answer.
     *
     * <p>The reminder stays {@link ReminderStatus#PENDING}, so it is tried again, until the
     * failed attempt number {@value #MAX_REMINDER_ATTEMPTS} makes it
     * {@link ReminderStatus#UNDELIVERABLE}. Does nothing once the reminder is no longer
     * pending.
     */
    public void recordFailedReminderAttempt() {
        if (reminderStatus != ReminderStatus.PENDING) {
            return;
        }
        reminderAttempts++;
        if (reminderAttempts >= MAX_REMINDER_ATTEMPTS) {
            reminderStatus = ReminderStatus.UNDELIVERABLE;
        }
    }

    /**
     * Gives up the reminder at once, because no attempt can ever succeed, for example
     * because the mail server rejected the address.
     *
     * <p>Does nothing if the reminder was already sent.
     */
    public void markReminderUndeliverable() {
        if (reminderStatus == ReminderStatus.PENDING) {
            reminderStatus = ReminderStatus.UNDELIVERABLE;
        }
    }

    /**
     * Returns when the reminder of this booking was sent.
     *
     * @return the instant of sending, or empty if no reminder has been sent yet
     */
    public Optional<Instant> getReminderSentAt() {
        return Optional.ofNullable(reminderSentAt);
    }

    /**
     * Returns where the reminder of this booking stands.
     *
     * @return {@code PENDING} until it is sent or given up
     */
    public ReminderStatus getReminderStatus() {
        return reminderStatus;
    }

    /**
     * Tells whether the booking still holds its time slot.
     *
     * @return {@code true} unless the booking was cancelled
     */
    public boolean isActive() {
        return status == BookingStatus.CONFIRMED;
    }

    /**
     * Tells whether the appointment has started by the given time.
     *
     * @param now the current local time of the shop, from the injected clock
     * @return {@code true} if the start time is not after {@code now}
     */
    public boolean hasStarted(LocalDateTime now) {
        return !startsAt.isAfter(now);
    }

    /**
     * Tells whether this booking blocks the time slot {@code [start, end)}.
     *
     * <p>Both intervals are half-open, so a booking that ends at 10:30 does not overlap
     * one that starts at 10:30. A cancelled booking never overlaps anything.
     *
     * @param start the start of the other slot
     * @param end the end of the other slot, exclusive; should be after {@code start}
     * @return {@code true} if this booking is active and shares at least one minute with
     *         the slot
     */
    public boolean overlaps(LocalDateTime start, LocalDateTime end) {
        return isActive() && startsAt.isBefore(end) && start.isBefore(endsAt);
    }

    /**
     * Tells whether this booking was made at the given business.
     *
     * <p>Used to stop one shop's owner from reading or changing another shop's bookings.
     *
     * @param other the business to compare with; must not be {@code null}
     * @return {@code true} if both refer to the same saved business row
     */
    public boolean belongsTo(Business other) {
        return Objects.equals(business.getId(), other.getId());
    }

    /**
     * Returns the id of the booked offering without loading the offering row.
     *
     * @return the offering's id, or {@code null} if the offering is not saved yet
     */
    public Long getServiceOfferingId() {
        return serviceOffering.getId();
    }

    /**
     * Returns the name of the booked offering; loads the offering if needed.
     *
     * @return the offering's name
     */
    public String getServiceName() {
        return serviceOffering.getName();
    }

    /**
     * Returns the display name of the shop; loads the business if needed.
     *
     * @return the business's name
     */
    public String getShopName() {
        return business.getName();
    }

    /**
     * Returns the shop's contact phone; loads the business if needed.
     *
     * @return the business's phone, which customers call to cancel or change
     */
    public String getShopPhone() {
        return business.getPhone();
    }

    /**
     * Returns the name submitted with this booking.
     *
     * @return this booking's contact name; the customer row holds no name at all
     */
    public String getContactName() {
        return contact.getFullName();
    }

    /**
     * Returns the customer's phone; loads the customer if needed.
     *
     * <p>The phone is the key that identifies the customer, so it is the same for every
     * booking of that customer and needs no copy per booking.
     *
     * @return the customer's phone
     */
    public String getCustomerPhone() {
        return customer.getPhone();
    }

    /**
     * Returns the email submitted with this booking, where its reminder is sent.
     *
     * @return this booking's contact email, or empty if none was given
     */
    public Optional<String> getContactEmail() {
        return contact.getEmail();
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public LocalDateTime getEndsAt() {
        return endsAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
