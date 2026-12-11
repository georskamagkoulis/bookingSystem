package gr.skam.booking.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests the shape of cancel tokens and their hash, without Spring. */
class CancelTokensTest {

    private final CancelTokens tokens = new CancelTokens(new ServiceTestSupport.CountingRandom());

    @Test
    void tokenIs43UrlSafeCharactersAndDiffersPerCall() {
        String first = tokens.newToken();
        String second = tokens.newToken();

        // 32 bytes of 0x01 in Base64url, without the "=" padding.
        assertThat(first).isEqualTo("AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE");
        assertThat(second).isNotEqualTo(first);
        assertThat(CancelTokens.hasTokenShape(first)).isTrue();
        assertThat(CancelTokens.hasTokenShape(second)).isTrue();
    }

    @Test
    void hashIsLowerCaseHexSha256() {
        // The standard SHA-256 test vector for "abc" (FIPS 180-2).
        assertThat(CancelTokens.hash("abc")).isEqualTo(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void rejectsAnythingThatIsNotExactlyAToken() {
        String token = tokens.newToken();

        assertThat(CancelTokens.hasTokenShape(token.substring(1))).isFalse();
        assertThat(CancelTokens.hasTokenShape(token + "A")).isFalse();
        assertThat(CancelTokens.hasTokenShape(token.substring(1) + "=")).isFalse();
        assertThat(CancelTokens.hasTokenShape(token.substring(1) + "/")).isFalse();
        assertThat(CancelTokens.hasTokenShape("")).isFalse();
    }
}
