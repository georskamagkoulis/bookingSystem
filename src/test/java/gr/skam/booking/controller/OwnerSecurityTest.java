package gr.skam.booking.controller;

import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import gr.skam.booking.config.JwtProperties;
import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.entity.OwnerAccount;
import gr.skam.booking.exception.InvalidCredentialsException;
import gr.skam.booking.repository.OwnerAccountRepository;
import gr.skam.booking.service.AuthService;
import gr.skam.booking.service.OwnerBookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Checks every property a token must have, one at a time.
 *
 * <p>Each negative test builds a token where exactly one thing is wrong and expects it to
 * be refused. A missing check in the security setup does not fail loudly; without these
 * tests nothing would show that it is gone. Tokens are built by hand, not with the
 * application's encoder, so the tests can also make tokens the encoder never would.
 */
@WebMvcTest({OwnerBookingController.class, AuthController.class})
@MockitoBean(types = {OwnerBookingService.class, AuthService.class,
        OwnerAccountRepository.class})
@Import(WebSecurityTestConfig.class)
class OwnerSecurityTest {

    private static final String BOOKINGS_URL = "/api/owner/bookings?date=2026-03-09";
    private static final LocalDate DAY = LocalDate.of(2026, 3, 9);
    private static final long OWNER_ID = 1L;
    private static final long BUSINESS_ID = 5L;
    private static final long NOW = WebSecurityTestConfig.NOW.getEpochSecond();

    private final MockMvcTester mvc;
    private final OwnerBookingService ownerBookings;
    private final AuthService authService;
    private final OwnerAccountRepository accounts;
    private final byte[] key;

    private OwnerAccount account;

    OwnerSecurityTest(MockMvcTester mvc, OwnerBookingService ownerBookings,
            AuthService authService, OwnerAccountRepository accounts,
            JwtProperties jwt) {
        this.mvc = mvc;
        this.ownerBookings = ownerBookings;
        this.authService = authService;
        this.accounts = accounts;
        // The bound key: ${random.value} would give a new value at every other lookup.
        this.key = HandMadeTokens.decodeKey(jwt.secret());
    }

    @BeforeEach
    void existingOwner() {
        account = mock(OwnerAccount.class);
        given(account.acceptsToken(eq(BUSINESS_ID), any())).willReturn(true);
        given(accounts.findById(OWNER_ID)).willReturn(Optional.of(account));
        given(ownerBookings.bookingsOn(anyLong(), any())).willReturn(List.of());
    }

    @Test
    void validTokenReachesTheServiceWithTheBusinessFromTheToken() throws Exception {
        MvcTestResult result = get(hs256(validClaims()));

        assertThat(result).hasStatusOk();
        verify(ownerBookings).bookingsOn(BUSINESS_ID, DAY);
    }

    @Test
    void businessIdInTheUrlIsIgnored() throws Exception {
        MvcTestResult result = mvc.get().uri(BOOKINGS_URL + "&businessId=99")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + hs256(validClaims()))
                .exchange();

        assertThat(result).hasStatusOk();
        verify(ownerBookings).bookingsOn(BUSINESS_ID, DAY);
    }

    @Test
    void noTokenAnswers401ProblemDetail() {
        MvcTestResult result = mvc.get().uri(BOOKINGS_URL).exchange();

        assertThat(result).hasStatus(401);
        assertThat(result).contentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).headers().hasValue(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
        verifyNoInteractions(ownerBookings);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRefused() throws Exception {
        assertRefused(HandMadeTokens.sign("HS256", "HmacSHA256", new byte[32], validClaims()));
    }

    @Test
    void tokenWithAChangedPayloadIsRefused() throws Exception {
        Map<String, Object> otherShop = validClaims();
        otherShop.put("biz", 6);

        assertRefused(HandMadeTokens.withClaims(hs256(validClaims()), otherShop));
    }

    @Test
    void unsignedTokenIsRefused() {
        assertRefused(HandMadeTokens.unsigned(validClaims()));
    }

    @Test
    void tokenSignedWithAnotherAlgorithmIsRefused() throws Exception {
        assertRefused(HandMadeTokens.sign("HS384", "HmacSHA384", key, validClaims()));
    }

    @Test
    void expiredTokenIsRefused() throws Exception {
        // Issued two hours ago, expired one second ago. Spring still accepts a token in the
        // very second of its "exp"; one second of grace is harmless.
        Map<String, Object> claims = validClaims();
        claims.put("iat", NOW - 7200);
        claims.put("exp", NOW - 1);

        assertRefused(hs256(claims));
    }

    @Test
    void publicPathsAreOpenOnlyForTheMethodsTheBookingPageUses() {
        assertThat(mvc.delete().uri("/api/businesses/demo-barber/bookings/1").exchange())
                .hasStatus(401);
        assertThat(mvc.put().uri("/api/businesses/demo-barber/services").exchange())
                .hasStatus(401);
    }

    @Test
    void tokenWithoutExpiryIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.remove("exp");

        assertRefused(hs256(claims));
    }

    @Test
    void tokenNotValidYetIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.put("nbf", NOW + 60);

        assertRefused(hs256(claims));
    }

    @Test
    void tokenFromAnotherIssuerIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.put("iss", "someone-else");

        assertRefused(hs256(claims));
    }

    @Test
    void tokenIssuedInTheFutureIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.put("iat", NOW + 60);

        assertRefused(hs256(claims));
    }

    @Test
    void tokenWithoutIssueTimeIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.remove("iat");

        assertRefused(hs256(claims));
    }

    @Test
    void tokenWithoutANumericOwnerIdIsRefused() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.put("sub", "owner@shop.example");

        assertRefused(hs256(claims));
    }

    @Test
    void tokenWithoutANumericBusinessIdIsRefused() throws Exception {
        Map<String, Object> missing = validClaims();
        missing.remove("biz");
        Map<String, Object> text = validClaims();
        text.put("biz", "5");

        assertRefused(hs256(missing));
        assertRefused(hs256(text));
    }

    @Test
    void tokenOfAnAccountTheDatabaseNoLongerAcceptsIsRefused() throws Exception {
        // Disabled, revoked or moved to another business: the entity says no.
        given(account.acceptsToken(eq(BUSINESS_ID), any())).willReturn(false);

        assertRefused(hs256(validClaims()));
    }

    @Test
    void tokenOfADeletedAccountIsRefused() throws Exception {
        given(accounts.findById(OWNER_ID)).willReturn(Optional.empty());

        assertRefused(hs256(validClaims()));
    }

    @Test
    void tokenWithoutTheOwnerScopeIsForbidden() throws Exception {
        Map<String, Object> claims = validClaims();
        claims.remove("scope");

        MvcTestResult result = get(hs256(claims));

        assertThat(result).hasStatus(403);
        assertThat(result).contentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        verifyNoInteractions(ownerBookings);
    }

    @Test
    void unlistedPathIsRefusedEvenWithAValidToken() throws Exception {
        MvcTestResult result = mvc.get().uri("/api/admin/stats")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + hs256(validClaims()))
                .exchange();

        assertThat(result).hasStatus(403);
    }

    @Test
    void loginNeedsNoTokenAndAFailureIs401() {
        given(authService.login(any())).willThrow(new InvalidCredentialsException());

        MvcTestResult result = login("{\"email\": \"a@shop.example\", \"password\": \"x\"}");

        assertThat(result).hasStatus(401);
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo("Wrong email or password");
    }

    @Test
    void loginWithMissingFieldsIs400() {
        MvcTestResult result = login("{\"email\": \"not-an-email\"}");

        assertThat(result).hasStatus(400);
        assertThat(result).bodyJson().extractingPath("$.errors.password").isNotNull();
        verifyNoInteractions(authService);
    }

    private MvcTestResult login(String body) {
        return mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult get(String token) {
        return mvc.get().uri(BOOKINGS_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange();
    }

    private void assertRefused(String token) {
        MvcTestResult result = get(token);

        assertThat(result).hasStatus(401);
        // The answer never says why the token failed.
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo("Log in to use this endpoint");
        verifyNoInteractions(ownerBookings);
    }

    private Map<String, Object> validClaims() {
        return HandMadeTokens.ownerClaims(OWNER_ID, BUSINESS_ID, NOW);
    }

    private String hs256(Map<String, Object> claims) throws GeneralSecurityException {
        return HandMadeTokens.sign("HS256", "HmacSHA256", key, claims);
    }
}
