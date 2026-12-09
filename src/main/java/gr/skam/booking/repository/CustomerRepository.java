package gr.skam.booking.repository;

import java.util.Optional;

import gr.skam.booking.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores and finds {@link Customer} rows. */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Finds a returning customer of a business by phone number.
     *
     * @param businessId the id of the business
     * @param phone the phone number, matched exactly as stored
     * @return the customer, or empty if this business has no customer with that phone
     */
    Optional<Customer> findByBusinessIdAndPhone(long businessId, String phone);
}
