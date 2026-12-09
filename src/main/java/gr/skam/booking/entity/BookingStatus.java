package gr.skam.booking.entity;

/**
 * Lifecycle state of a {@link Booking}.
 *
 * <p>Stored by name ({@code EnumType.STRING}), so reordering or adding constants never
 * changes the meaning of rows already in the database.
 */
public enum BookingStatus {

    /** The appointment holds its time slot. */
    CONFIRMED,

    /** The appointment was cancelled; its time slot is free again. */
    CANCELLED
}
