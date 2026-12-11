package gr.skam.booking.service;

import java.util.regex.Pattern;

/**
 * Brings phone numbers to one canonical form (E.164, for example {@code +306912345678}),
 * so the same phone typed in different ways is the same customer.
 *
 * <p>Greece is the default country: a 10-digit national number (mobile {@code 69...},
 * landline {@code 2...}) gets {@code +30}. The international prefix {@code 00} becomes
 * {@code +}. A number that already starts with {@code +} is kept. Anything else is kept
 * as typed, because its country cannot be guessed. The input is assumed to have the shape
 * Bean Validation already checked: an optional {@code +} and digits only.
 */
final class PhoneNumbers {

    private static final String GREECE = "+30";

    /** Greek national numbers: 10 digits, mobile 69x or landline 2x. */
    private static final Pattern GREEK_NATIONAL = Pattern.compile("69[0-9]{8}|2[0-9]{9}");

    private static final String INTERNATIONAL_PREFIX = "00";

    private PhoneNumbers() {
    }

    // The one place phones are normalized; every lookup, count and insert uses its result.
    static String canonical(String phone) {
        if (phone.startsWith("+")) {
            return phone;
        }
        if (phone.startsWith(INTERNATIONAL_PREFIX)) {
            return "+" + phone.substring(INTERNATIONAL_PREFIX.length());
        }
        if (GREEK_NATIONAL.matcher(phone).matches()) {
            return GREECE + phone;
        }
        return phone;
    }
}
