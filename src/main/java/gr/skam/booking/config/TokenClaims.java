package gr.skam.booking.config;

/**
 * Names and fixed values inside an owner's login token, shared by the code that issues
 * tokens and the code that checks them.
 */
public final class TokenClaims {

    /** Who issued the token; tokens from anyone else are rejected. */
    public static final String ISSUER = "booking-system";

    /** Claim with the id of the business the owner manages. */
    public static final String BUSINESS_ID = "biz";

    /** Claim with the token's permissions; Spring turns each one into a "SCOPE_" authority. */
    public static final String SCOPE = "scope";

    /** The only scope so far: full access to one's own business. */
    public static final String OWNER_SCOPE = "owner";

    private TokenClaims() {
    }
}
