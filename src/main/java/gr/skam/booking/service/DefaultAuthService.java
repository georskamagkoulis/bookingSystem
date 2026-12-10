package gr.skam.booking.service;

import java.util.Objects;
import java.util.Optional;

import gr.skam.booking.config.TokenIssuer;
import gr.skam.booking.dto.LoginRequest;
import gr.skam.booking.dto.LoginResponse;
import gr.skam.booking.entity.OwnerAccount;
import gr.skam.booking.exception.InvalidCredentialsException;
import gr.skam.booking.repository.OwnerAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultAuthService implements AuthService {

    private final OwnerAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;

    /**
     * A hash of a fixed text, made once by the same encoder as the real hashes, so it
     * costs the same time to check. Checked when the email is unknown, so that a missing
     * account answers as slowly as a wrong password.
     */
    private final String dummyHash;

    DefaultAuthService(OwnerAccountRepository accounts, PasswordEncoder passwords,
            TokenIssuer tokens) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.tokens = tokens;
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
        boolean matches = BcryptLimit.fits(password) && passwords.matches(password,
                account.map(OwnerAccount::getPasswordHash).orElse(dummyHash));
        return account.filter(found -> matches && found.isEnabled())
                .map(found -> tokens.issue(found.getId(), found.getBusinessId()))
                .orElseThrow(InvalidCredentialsException::new);
    }
}
