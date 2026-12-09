package gr.skam.booking.entity;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A login for the owner (or staff) of one business.
 *
 * <p>Only a password hash is stored, never the password. The email is kept in lower case,
 * so {@code Owner@Shop.gr} and {@code owner@shop.gr} are the same login. A business may
 * have several accounts; an account manages exactly one business.
 *
 * <p>A login token only proves who its holder is. Whether that is still allowed is decided
 * here, on every request: a disabled account, or a token issued before
 * {@code tokensValidFrom}, is refused even though its signature is fine.
 */
@Entity
@Table(name = "owner_account")
public class OwnerAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "tokens_valid_from", nullable = false)
    private Instant tokensValidFrom;

    /** Required by JPA, which instantiates entities through reflection. */
    protected OwnerAccount() {
    }

    /**
     * Creates an enabled account that is not yet saved.
     *
     * @param business the business the account manages
     * @param email the login email; stored trimmed and in lower case
     * @param passwordHash the encoded password, for example a {@code {bcrypt}...} string;
     *                     never the password itself
     * @param createdAt when the account is created; tokens issued before it are refused
     * @throws NullPointerException if any argument is {@code null}
     */
    public OwnerAccount(Business business, String email, String passwordHash,
            Instant createdAt) {
        this.business = Objects.requireNonNull(business, "business");
        this.email = normalizeEmail(Objects.requireNonNull(email, "email"));
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.tokensValidFrom = wholeSeconds(Objects.requireNonNull(createdAt, "createdAt"));
        this.enabled = true;
    }

    /**
     * Brings an email to the form accounts are stored and looked up in.
     *
     * @param email the address as typed; must not be {@code null}
     * @return the address trimmed and in lower case
     */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether a token issued for this account may still be used.
     *
     * @param businessId the business id written in the token
     * @param issuedAt when the token was issued, in whole seconds as tokens store it
     * @return {@code true} if the account is enabled, still manages that business, and the
     *         token was issued after its tokens were last revoked
     */
    public boolean acceptsToken(long businessId, Instant issuedAt) {
        return enabled && business.getId() == businessId
                && !issuedAt.isBefore(tokensValidFrom);
    }

    /**
     * Tells whether the account may log in.
     *
     * @return {@code false} once the account has been disabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /** Blocks logins and every token already issued, for example when a shop leaves. */
    public void disable() {
        enabled = false;
    }

    /**
     * Makes every token issued so far unusable, for example after a password leak.
     *
     * @param now the current instant from the injected clock
     */
    public void revokeTokens(Instant now) {
        tokensValidFrom = wholeSeconds(now);
    }

    public Long getId() {
        return id;
    }

    /**
     * Returns the id of the managed business without loading the business row.
     *
     * @return the business id
     */
    public Long getBusinessId() {
        return business.getId();
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    // Tokens keep times in whole seconds; finer precision here would reject a token
    // issued in the same second as the revocation.
    private static Instant wholeSeconds(Instant instant) {
        return instant.truncatedTo(ChronoUnit.SECONDS);
    }
}
