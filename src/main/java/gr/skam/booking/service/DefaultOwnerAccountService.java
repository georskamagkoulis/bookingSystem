package gr.skam.booking.service;

import java.time.Clock;
import java.util.Objects;

import gr.skam.booking.entity.OwnerAccount;
import gr.skam.booking.repository.OwnerAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultOwnerAccountService implements OwnerAccountService {

    private static final int MIN_PASSWORD_CHARS = 12;
    private static final String EMAIL_TAKEN = "This email already has an account";

    private final OwnerAccountRepository accounts;
    private final ShopLookup shop;
    private final PasswordEncoder passwords;
    private final Clock clock;

    DefaultOwnerAccountService(OwnerAccountRepository accounts, ShopLookup shop,
            PasswordEncoder passwords, Clock clock) {
        this.accounts = accounts;
        this.shop = shop;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void createOwner(String slug, String email, String password) {
        if (password.length() < MIN_PASSWORD_CHARS || !BcryptLimit.fits(password)) {
            throw new IllegalArgumentException("The password must have at least "
                    + MIN_PASSWORD_CHARS + " characters and at most "
                    + BcryptLimit.MAX_PASSWORD_BYTES + " bytes");
        }
        String normalized = OwnerAccount.normalizeEmail(email);
        if (accounts.existsByEmail(normalized)) {
            throw new IllegalArgumentException(EMAIL_TAKEN);
        }
        String hash = Objects.requireNonNull(passwords.encode(password));
        try {
            // Flush now, so a concurrent call that took the email fails here, as a clear
            // error, and not later at commit as a 500.
            accounts.saveAndFlush(new OwnerAccount(shop.business(slug), normalized, hash,
                    clock.instant()));
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException(EMAIL_TAKEN, e);
        }
    }
}
