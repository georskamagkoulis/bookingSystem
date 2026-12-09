package gr.skam.booking.repository;

import java.util.Optional;

import gr.skam.booking.entity.Business;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores and finds {@link Business} rows. */
public interface BusinessRepository extends JpaRepository<Business, Long> {

    /**
     * Finds a business by its public URL identifier.
     *
     * @param slug the slug, matched exactly (case-sensitive)
     * @return the business, or empty if no business has this slug
     */
    Optional<Business> findBySlug(String slug);
}
