package gr.skam.booking.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import gr.skam.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    /**
     * Counts the confirmed bookings of one phone number at a business that start after a
     * given time.
     *
     * <p>Bookings of the same phone at other businesses never count, nor do cancelled
     * ones, nor a booking that starts exactly at {@code after}.
     *
     * @param businessId the id of the business
     * @param phone the customer's phone, matched exactly as stored
     * @param after the current local time of the shop, excluded
     * @return how many upcoming bookings that phone holds at the business; 0 for a phone
     *         the business has never seen
     */
    @Query("""
            select count(b) from Booking b
            where b.business.id = :businessId
              and b.customer.phone = :phone
              and b.status = gr.skam.booking.entity.BookingStatus.CONFIRMED
              and b.startsAt > :after""")
    long countConfirmedByPhoneStartingAfter(long businessId, String phone,
            LocalDateTime after);

    /**
     * Lists every booking of a business that starts inside a time window, cancelled ones
     * included, with the customer and offering already loaded.
     *
     * @param businessId the id of the business; bookings of other businesses never match
     * @param from the first local time included
     * @param to the first local time excluded; should be after {@code from}
     * @return the bookings sorted by start time, then id; empty if there are none
     */
    @Query("""
            select b from Booking b
            join fetch b.customer
            join fetch b.serviceOffering
            where b.business.id = :businessId
              and b.startsAt >= :from and b.startsAt < :to
            order by b.startsAt, b.id""")
    List<Booking> findAllStartingBetween(long businessId, LocalDateTime from,
            LocalDateTime to);

    /**
     * Lists the bookings, of every business, whose reminder is due.
     *
     * <p>A reminder is due for a confirmed booking with a contact email whose reminder
     * is still pending (neither sent nor given up) and that starts inside
     * {@code (from, to]}. The window is open at {@code from}: a booking starting exactly
     * now has started and gets no reminder. Cancelled bookings never match. The business
     * and offering are loaded in the same query, because the reminder text needs the shop
     * and service names.
     *
     * @param from the current local time of the shop, excluded
     * @param to the latest start that is already due, included; should be after
     *           {@code from}
     * @return the due bookings sorted by start time, then id; empty if there are none
     */
    @Query("""
            select b from Booking b
            join fetch b.business
            join fetch b.serviceOffering
            where b.status = gr.skam.booking.entity.BookingStatus.CONFIRMED
              and b.startsAt > :from and b.startsAt <= :to
              and b.reminderStatus = gr.skam.booking.entity.ReminderStatus.PENDING
              and b.contact.email is not null
            order by b.startsAt, b.id""")
    List<Booking> findDueForReminder(LocalDateTime from, LocalDateTime to);

    /**
     * Finds the booking that a customer's cancel link points to.
     *
     * <p>Matched by the hash of the token, through the unique index on that column. The
     * business and offering are loaded in the same query, because the cancel page shows
     * the shop and service names.
     *
     * @param cancelTokenHash the SHA-256 of the token in lower-case hex
     * @return the booking, or empty if no booking has that hash
     */
    @Query("""
            select b from Booking b
            join fetch b.business
            join fetch b.serviceOffering
            where b.cancelTokenHash = :cancelTokenHash""")
    Optional<Booking> findByCancelTokenHash(String cancelTokenHash);

    /**
     * Deletes the cancel token hash of a booking, so its cancel link opens nothing any more.
     *
     * <p>A bulk update, which goes straight to the database and bypasses the persistence
     * context. Pending changes are therefore flushed first, and the context is cleared
     * afterwards: otherwise a later flush of the managed booking, which still holds the
     * old hash in memory, could write it back with the rest of the row. Entities loaded
     * before the call are detached afterwards; read what you need from them, but do not
     * change them.
     *
     * @param bookingId the booking whose link must stop working; nothing happens if it
     *                  does not exist or has no hash
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Booking b set b.cancelTokenHash = null where b.id = :bookingId")
    void forgetCancelToken(long bookingId);

    /**
     * Finds one booking of a business.
     *
     * <p>A booking of another business is not found, exactly like a missing id, so an
     * owner can neither see nor change another shop's bookings by guessing ids.
     *
     * @param id the booking id
     * @param businessId the id of the business the booking must belong to
     * @return the booking with its customer and offering loaded, or empty
     */
    @Query("""
            select b from Booking b
            join fetch b.customer
            join fetch b.serviceOffering
            where b.id = :id and b.business.id = :businessId""")
    Optional<Booking> findByIdAndBusinessId(long id, long businessId);
}
