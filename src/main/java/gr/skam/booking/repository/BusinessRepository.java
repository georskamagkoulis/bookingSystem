package gr.skam.booking.repository;

import java.util.Optional;

import gr.skam.booking.entity.Business;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Stores and finds {@link Business} rows. */
public interface BusinessRepository extends JpaRepository<Business, Long> {

    /**
     * Finds a business by its public URL identifier.
     *
     * @param slug the slug, matched exactly (case-sensitive)
     * @return the business, or empty if no business has this slug
     */
    Optional<Business> findBySlug(String slug);

    /**
     * Finds a business by slug and locks its row until the current transaction ends.
     *
     * <p>Runs {@code SELECT ... FOR UPDATE}. A second transaction that asks for the same
     * business waits here until the first commits or rolls back. Booking uses this to
     * make "check the slot is free, then insert" atomic per business, so two customers
     * can never book the same slot at the same moment. Must be called inside a
     * transaction.
     *
     * @param slug the slug, matched exactly (case-sensitive)
     * @return the locked business, or empty if no business has this slug
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Business b where b.slug = :slug")
    Optional<Business> findBySlugForUpdate(String slug);
}
