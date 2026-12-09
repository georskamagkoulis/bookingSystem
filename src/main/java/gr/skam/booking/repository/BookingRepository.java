package gr.skam.booking.repository;

import java.time.LocalDateTime;
import java.util.List;

import gr.skam.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Stores and finds {@link Booking} rows. */
public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Lists the confirmed bookings of a business that start inside a time window.
     *
     * <p>The window is half-open, {@code [from, to)}: a booking that starts exactly at
     * {@code to} is not included, so consecutive windows (one per day) never return the
     * same booking twice. Cancelled bookings are left out.
     *
     * @param businessId the id of the business
     * @param from the first local time included
     * @param to the first local time excluded; should be after {@code from}
     * @return the bookings sorted by start time; empty if there are none
     */
    @Query("""
            select b from Booking b
            where b.business.id = :businessId
              and b.status = gr.skam.booking.entity.BookingStatus.CONFIRMED
              and b.startsAt >= :from and b.startsAt < :to
            order by b.startsAt""")
    List<Booking> findConfirmedStartingBetween(long businessId, LocalDateTime from,
            LocalDateTime to);

    /**
     * Lists the confirmed bookings of a business that share time with a slot.
     *
     * <p>Uses the same half-open rule as {@link Booking#overlaps}: a booking overlaps
     * {@code [from, to)} when it starts before {@code to} and ends after {@code from}.
     * Unlike {@link #findConfirmedStartingBetween}, this also finds a booking that
     * started before the slot and is still running.
     *
     * @param businessId the id of the business
     * @param from the start of the slot
     * @param to the end of the slot, exclusive; should be after {@code from}
     * @return the overlapping bookings sorted by start time; empty if the slot is free
     */
    @Query("""
            select b from Booking b
            where b.business.id = :businessId
              and b.status = gr.skam.booking.entity.BookingStatus.CONFIRMED
              and b.startsAt < :to and b.endsAt > :from
            order by b.startsAt""")
    List<Booking> findConfirmedOverlapping(long businessId, LocalDateTime from,
            LocalDateTime to);
}
