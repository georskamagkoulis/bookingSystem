package gr.skam.booking.config;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Checks that a misconfigured origin stops the application instead of opening the API
 * or silently never matching.
 */
class CorsPropertiesTest {

    @Test
    void missingListMeansNoOrigins() {
        assertThat(new CorsProperties(null).allowedOrigins()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://shop.example", "https://shop.example:8443",
        "http://localhost:5500"})
    void exactOriginsAreKept(String origin) {
        assertThat(new CorsProperties(List.of(origin)).allowedOrigins()).containsExactly(origin);
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "null", "shop.example", "https://shop.example/",
        "https://user.github.io/barbershop-template", "https://shop.example?x=1",
        "https://shop.example#top", "https://me@shop.example", "http://shop.example",
        "http://127.0.0.1:5500", "ftp://shop.example", "https://shop example"})
    void anythingButAnExactSafeOriginIsRejected(String origin) {
        List<String> origins = List.of(origin);

        assertThatIllegalArgumentException().isThrownBy(() -> new CorsProperties(origins));
    }
}
