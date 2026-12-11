package gr.skam.booking.entity;

/**
 * Where the reminder of a {@link Booking} stands.
 *
 * <p>Stored by name ({@code EnumType.STRING}), so reordering or adding constants never
 * changes the meaning of rows already in the database. Only {@link #PENDING} bookings
 * are picked by the reminder scheduler.
 */
public enum ReminderStatus {

    /** Not sent yet; the scheduler sends it once the appointment is less than 24h away. */
    PENDING,

    /** Accepted by the mail server; never sent again. */
    SENT,

    /**
     * Given up: the address was rejected, or every allowed attempt failed. The owner sees
     * this and can call the customer instead.
     */
    UNDELIVERABLE
}
