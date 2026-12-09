package gr.skam.booking.repository;

import java.util.List;
import java.util.Optional;

import gr.skam.booking.entity.ServiceOffering;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Stores and finds {@link ServiceOffering} rows. */
public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, Long> {

    /**
     * Lists the offerings a business currently sells, for its booking page.
     *
     * @param businessId the id of the business
     * @return the active offerings sorted by name; empty if there are none
     */
    @Query("""
            select s from ServiceOffering s
            where s.business.id = :businessId and s.active = true
            order by s.name""")
    List<ServiceOffering> findActiveByBusinessId(long businessId);

    /**
     * Finds one offering only if it belongs to the given business.
     *
     * <p>Looking up by both ids stops a request for one shop from reaching another
     * shop's offering by guessing its id.
     *
     * @param id the id of the offering
     * @param businessId the id of the business that must own it
     * @return the offering, or empty if it does not exist or belongs to another business
     */
    Optional<ServiceOffering> findByIdAndBusinessId(long id, long businessId);
}
