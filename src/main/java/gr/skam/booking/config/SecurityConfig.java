package gr.skam.booking.config;

import java.time.Duration;
import java.util.List;

import gr.skam.booking.repository.OwnerAccountRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Who may call which endpoint, how owners prove who they are, and which web pages may
 * call the API from a browser.
 *
 * <p>Customers use the public endpoints without logging in. Owners log in once, get a
 * signed token (JWT), and send it in the {@code Authorization: Bearer ...} header; the
 * server keeps no session. Anything not listed here is refused. How tokens are signed and
 * checked is in {@link JwtConfig}.
 */
@Configuration
@EnableConfigurationProperties(CorsProperties.class)
class SecurityConfig {

    /** How long a browser may cache a preflight answer before asking again. */
    private static final Duration PREFLIGHT_CACHE = Duration.ofHours(1);

    /** The authority Spring derives from the token's {@code scope} claim. */
    private static final String OWNER_AUTHORITY = "SCOPE_" + TokenClaims.OWNER_SCOPE;

    /** The customer's cancel endpoints; the token travels in the body, never in the URL. */
    private static final String CANCELLATIONS = "/api/public/cancellations/";

    /**
     * Builds the security rules for every request.
     *
     * <p>CSRF protection is off on purpose: it protects cookie-based sessions, and this API
     * has none. A browser never adds the bearer token by itself, so another site cannot
     * make a logged-in owner's browser send an authenticated request.
     *
     * @param http Spring's builder for the filter chain
     * @param cors the allowed origins, methods and headers per path
     * @param accounts the owner accounts, checked again on every authenticated request
     * @return the filter chain that guards the whole API
     */
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, CorsConfigurationSource cors,
            OwnerAccountRepository accounts) {
        ProblemResponses problems = new ProblemResponses();
        OwnerTokenConverter owners = new OwnerTokenConverter(accounts);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                // Only bearer tokens log in: no Basic auth, login page or logout endpoint.
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rules -> rules
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        // Per method, so a new endpoint under /api/businesses is refused until
                        // it is listed here, instead of being public by accident.
                        .requestMatchers(HttpMethod.GET, "/api/businesses/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/businesses/*/bookings").permitAll()
                        // The cancel link's token in the body is the proof. POST only, so link
                        // scanners (GET) reach nothing.
                        .requestMatchers(HttpMethod.POST, CANCELLATIONS + "lookup",
                                CANCELLATIONS + "cancel").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/api/owner/**").hasAuthority(OWNER_AUTHORITY)
                        // Spring Boot forwards errors here; without it every error became 401.
                        .requestMatchers("/error").permitAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(owners))
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .build();
    }

    /**
     * Hashes and checks owners' passwords.
     *
     * <p>Stores BCrypt hashes with a {@code {bcrypt}} prefix, so a stronger algorithm can
     * replace BCrypt later without breaking the passwords already stored.
     *
     * @return the delegating encoder with BCrypt as the default
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Lists which web pages may call the API from a browser.
     *
     * <p>Only the public endpoints the booking and cancel pages use. Login and owner
     * endpoints get no CORS rules until there is an owner page with an origin of its own,
     * so until then a script on the booking page cannot call them from a browser. No
     * cookies anywhere.
     *
     * @param cors the allowed origins
     * @return the CORS rules per path
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties cors) {
        CorsConfiguration publicApi = new CorsConfiguration();
        publicApi.setAllowedOrigins(cors.allowedOrigins());
        publicApi.setAllowedMethods(List.of(HttpMethod.GET.name(), HttpMethod.POST.name()));
        publicApi.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE));
        publicApi.setAllowCredentials(false);
        publicApi.setMaxAge(PREFLIGHT_CACHE);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/health", publicApi);
        source.registerCorsConfiguration("/api/businesses/**", publicApi);
        CorsConfiguration cancellations = new CorsConfiguration(publicApi);
        cancellations.setAllowedMethods(List.of(HttpMethod.POST.name()));
        source.registerCorsConfiguration(CANCELLATIONS + "*", cancellations);
        return source;
    }
}
