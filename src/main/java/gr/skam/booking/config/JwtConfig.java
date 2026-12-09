package gr.skam.booking.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signs and checks the owners' login tokens (HS256 JWT) with the key from
 * {@link JwtProperties}.
 *
 * <p>Kept apart from {@link SecurityConfig}, which decides who may call what: this class
 * only decides whether a token is genuine and still valid.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
class JwtConfig {

    /** Owner ids are database ids: digits only, and short enough for a {@code long}. */
    private static final Pattern NUMERIC_ID = Pattern.compile("[0-9]{1,18}");

    /**
     * Checks the tokens that owners send.
     *
     * <p>Accepts only HS256 tokens signed with our key (so {@code alg: none} and tokens
     * signed with any other algorithm fail), issued by this application, with an expiry
     * that has not passed by the injected clock, issued not later than now, and carrying a
     * numeric owner id and a business id. {@code setJwtValidator} replaces Spring's
     * default checks, so every check that must run is listed here, the expiry check
     * included.
     *
     * @param jwt the signing key and token lifetime
     * @param clock the application clock, so tests can move time forward
     * @return the decoder Spring Security uses for every bearer token
     */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties jwt, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwt.signingKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // No clock skew: the server both issues and checks the tokens, on the same clock.
        JwtTimestampValidator notExpired = new JwtTimestampValidator(Duration.ZERO);
        notExpired.setClock(clock);
        notExpired.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                notExpired,
                new JwtIssuerValidator(TokenClaims.ISSUER),
                // Spring fills a missing "iat" with exp minus one second before these checks
                // run, so "present" is not enough: an issue time in the future is refused.
                new JwtClaimValidator<Instant>(JwtClaimNames.IAT,
                        iat -> iat != null && !iat.isAfter(clock.instant())),
                new JwtClaimValidator<String>(JwtClaimNames.SUB,
                        sub -> sub != null && NUMERIC_ID.matcher(sub).matches()),
                new JwtClaimValidator<>(TokenClaims.BUSINESS_ID,
                        Number.class::isInstance)));
        return decoder;
    }

    /**
     * Signs login tokens for the services, which so get the lifetime but never the key.
     *
     * @param encoder the HS256 encoder
     * @param jwt the token lifetime
     * @param clock the application clock
     * @return the token issuer
     */
    @Bean
    TokenIssuer tokenIssuer(JwtEncoder encoder, JwtProperties jwt, Clock clock) {
        return new TokenIssuer(encoder, jwt.ttl(), clock);
    }

    /**
     * Signs the tokens handed out at login.
     *
     * @param jwt the signing key
     * @return an HS256 encoder with the same key the decoder checks against
     */
    @Bean
    JwtEncoder jwtEncoder(JwtProperties jwt) {
        return NimbusJwtEncoder.withSecretKey(jwt.signingKey())
                .algorithm(MacAlgorithm.HS256)
                .build();
    }
}
