package gr.skam.booking.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests the canonical (E.164) form of phone numbers, with Greece as the default. */
class PhoneNumbersTest {

    @Test
    void greekMobileInEveryUsualFormBecomesTheSameNumber() {
        assertThat(PhoneNumbers.canonical("6912345678")).isEqualTo("+306912345678");
        assertThat(PhoneNumbers.canonical("+306912345678")).isEqualTo("+306912345678");
        assertThat(PhoneNumbers.canonical("00306912345678")).isEqualTo("+306912345678");
    }

    @Test
    void greekLandlineGetsTheCountryCode() {
        assertThat(PhoneNumbers.canonical("2101234567")).isEqualTo("+302101234567");
    }

    @Test
    void otherCountriesKeepTheirCode() {
        assertThat(PhoneNumbers.canonical("+4915112345678")).isEqualTo("+4915112345678");
        assertThat(PhoneNumbers.canonical("004915112345678")).isEqualTo("+4915112345678");
    }

    @Test
    void numbersWhoseCountryCannotBeGuessedAreKeptAsTyped() {
        // 10 digits, but neither a Greek mobile (69) nor a landline (2).
        assertThat(PhoneNumbers.canonical("5551234567")).isEqualTo("5551234567");
        assertThat(PhoneNumbers.canonical("691234567890")).isEqualTo("691234567890");
    }
}
