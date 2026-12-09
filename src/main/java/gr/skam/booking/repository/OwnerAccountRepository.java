package gr.skam.booking.repository;

import java.util.Optional;

import gr.skam.booking.entity.OwnerAccount;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores and finds {@link OwnerAccount} rows. */
public interface OwnerAccountRepository extends JpaRepository<OwnerAccount, Long> {

    /**
     * Finds an account by its login email.
     *
     * @param email the email in the stored form, see {@link OwnerAccount#normalizeEmail}
     * @return the account, or empty if no account has this email
     */
    Optional<OwnerAccount> findByEmail(String email);

    /**
     * Tells whether an email is already used by an account.
     *
     * @param email the email in the stored form
     * @return {@code true} if an account has this email
     */
    boolean existsByEmail(String email);
}
