package gr.skam.booking.entity;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/** Checks when an account still accepts a token, the core of token revocation. */
class OwnerAccountTest {

    private static final long BUSINESS_ID = 5L;
    private static final Instant CREATED = Instant.parse("2026-03-02T08:05:00.700Z");

    private OwnerAccount account;

    @BeforeEach
    void createAccount() {
        // A saved business has an id; a mock stands in for one without a database.
        Business business = mock(Business.class);
        given(business.getId()).willReturn(BUSINESS_ID);
        account = new OwnerAccount(business, "  Owner@Shop.GR ", "{bcrypt}hash", CREATED);
    }

    @Test
    void storesTheEmailTrimmedInLowerCase() {
        assertThat(account.getEmail()).isEqualTo("owner@shop.gr");
    }

    @Test
    void acceptsATokenOfItsBusinessIssuedInTheSameSecond() {
        // Tokens store whole seconds: 08:05:00 must not count as "before" 08:05:00.700.
        assertThat(account.acceptsToken(BUSINESS_ID, Instant.parse("2026-03-02T08:05:00Z")))
                .isTrue();
    }

    @Test
    void refusesATokenForAnotherBusiness() {
        assertThat(account.acceptsToken(6L, CREATED.plusSeconds(60))).isFalse();
    }

    @Test
    void refusesEveryTokenOnceDisabled() {
        account.disable();

        assertThat(account.isEnabled()).isFalse();
        assertThat(account.acceptsToken(BUSINESS_ID, CREATED.plusSeconds(60))).isFalse();
    }

    @Test
    void refusesTokensIssuedBeforeARevocation() {
        Instant revokedAt = CREATED.plusSeconds(3600);
        account.revokeTokens(revokedAt);

        assertThat(account.acceptsToken(BUSINESS_ID, revokedAt.minusSeconds(1))).isFalse();
        assertThat(account.acceptsToken(BUSINESS_ID, revokedAt)).isTrue();
    }
}
