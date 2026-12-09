package gr.skam.booking.config;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;

import gr.skam.booking.repository.OwnerAccountRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

/**
 * Turns a token whose signature and dates are valid into the logged-in owner, after
 * checking the account in the database.
 *
 * <p>The signature only proves that this server issued the token. This step makes the
 * database the judge of what is still allowed, so disabling an account or revoking its
 * tokens takes effect on the next request instead of when the token expires. Not a bean:
 * {@link SecurityConfig} creates it, so Spring MVC does not pick it up as a converter.
 */
class OwnerTokenConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final OwnerAccountRepository accounts;
    private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

    OwnerTokenConverter(OwnerAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        // The decoder's validators already guarantee these claims exist and have this shape.
        long ownerId = Long.parseLong(jwt.getSubject());
        Number businessClaim = Objects.requireNonNull(jwt.getClaim(TokenClaims.BUSINESS_ID));
        long businessId = businessClaim.longValue();
        Instant issuedAt = Objects.requireNonNull(jwt.getIssuedAt());

        boolean allowed = accounts.findById(ownerId)
                .filter(account -> account.acceptsToken(businessId, issuedAt))
                .isPresent();
        if (!allowed) {
            // Same answer as for a bad signature: the caller learns nothing about why.
            throw new InvalidBearerTokenException("Invalid token");
        }
        Collection<GrantedAuthority> authorities = scopes.convert(jwt);
        return new PreAuthenticatedAuthenticationToken(
                new OwnerPrincipal(ownerId, businessId), jwt, authorities);
    }
}
