package gr.skam.booking.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import gr.skam.booking.dto.LoginResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/**
 * Signs the login token of an owner.
 *
 * <p>The token holds ids only, never an email or name: its payload is Base64, not
 * encrypted, and anyone holding it can read it. Created by {@link JwtConfig}, so code
 * that issues tokens never sees the signing key.
 */
public final class TokenIssuer {

    // The encoder's default header is RS256, which would not match our HMAC key.
    private static final JwsHeader HS256 = JwsHeader.with(MacAlgorithm.HS256).build();

    private final JwtEncoder encoder;
    private final Duration ttl;
    private final Clock clock;

    TokenIssuer(JwtEncoder encoder, Duration ttl, Clock clock) {
        this.encoder = encoder;
        this.ttl = ttl;
        this.clock = clock;
    }

    /**
     * Signs a token for an owner that has just proven who they are.
     *
     * @param ownerId the id of the owner's account
     * @param businessId the id of the business the owner manages
     * @return the token and its expiry, which equals the token's {@code exp} claim
     */
    public LoginResponse issue(long ownerId, long businessId) {
        // Whole seconds, as the token stores them, so expiresAt matches the "exp" claim.
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(TokenClaims.ISSUER)
                .subject(String.valueOf(ownerId))
                .claim(TokenClaims.BUSINESS_ID, businessId)
                .claim(TokenClaims.SCOPE, TokenClaims.OWNER_SCOPE)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(HS256, claims)).getTokenValue();
        return new LoginResponse(token, expiresAt);
    }
}
