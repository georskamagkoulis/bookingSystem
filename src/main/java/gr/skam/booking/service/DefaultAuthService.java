package gr.skam.booking.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import gr.skam.booking.config.TokenIssuer;
import gr.skam.booking.dto.LoginRequest;
import gr.skam.booking.dto.LoginResponse;
import gr.skam.booking.entity.OwnerAccount;
import gr.skam.booking.exception.InvalidCredentialsException;
import gr.skam.booking.repository.OwnerAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultAuthService implements AuthService {

    /** BCrypt uses only the first 72 bytes; longer passwords are refused, not cut. */
    private static final int MAX_PASSWORD_BYTES = 72;
    private static final int MIN_PASSWORD_CHARS = 12;
    private static final String EMAIL_TAKEN = "This email already has an account";

    private final OwnerAccountRepository accounts;
    private final ShopLookup shop;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final Clock clock;

    /**
     * A hash of a fixed text, made once by the same encoder as the real hashes, so it
     * costs the same time to check. Checked when the email is unknown, so that a missing
     * account answers as slowly as a wrong password.
     */
    private final String dummyHash;

    DefaultAuthService(OwnerAccountRepository accounts, ShopLookup shop,
            PasswordEncoder passwords, TokenIssuer tokens, Clock clock) {
        this.accounts = accounts;
        this.shop = shop;
        this.passwords = passwords;
        this.tokens = tokens;
        this.clock = clock;
        // encode() is declared nullable (it returns null only for a null password).
        this.dummyHash = Objects.requireNonNull(
                passwords.encode("timing-equalizer-not-a-password"));
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String password = request.password();
        Optional<OwnerAccount> account = accounts.findByEmail(
                OwnerAccount.normalizeEmail(request.email()));
        // A too long password could never have been stored; refuse it without hashing,
        // because BCrypt throws on it, which would answer 500 instead of 401.
        boolean matches = fitsBcrypt(password) && passwords.matches(password,
                account.map(OwnerAccount::getPasswordHash).orElse(dummyHash));
        return account.filter(found -> matches && found.isEnabled())
                .map(found -> tokens.issue(found.getId(), found.getBusinessId()))
                .orElseThrow(InvalidCredentialsException::new);
    }

    @Override
    @Transactional
    public void createOwner(String slug, String email, String password) {
        if (password.length() < MIN_PASSWORD_CHARS || !fitsBcrypt(password)) {
            throw new IllegalArgumentException("The password must have at least "
                    + MIN_PASSWORD_CHARS + " characters and at most " + MAX_PASSWORD_BYTES
                    + " bytes");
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

    private static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }
}
