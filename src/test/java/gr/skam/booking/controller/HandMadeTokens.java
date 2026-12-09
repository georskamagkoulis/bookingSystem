package gr.skam.booking.controller;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Builds JWTs by hand for the security tests, including broken ones the application's
 * encoder would never produce: unsigned, wrong algorithm, missing or wrong claims.
 */
final class HandMadeTokens {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private HandMadeTokens() {
    }

    /** Decodes the Base64 key from {@code booking.jwt.secret}. */
    static byte[] decodeKey(String base64) {
        return Base64.getDecoder().decode(base64);
    }

    /** The claims the application itself issues, valid for two hours from {@code now}. */
    static Map<String, Object> ownerClaims(long ownerId, long businessId, long now) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", "booking-system");
        claims.put("sub", String.valueOf(ownerId));
        claims.put("biz", businessId);
        claims.put("scope", "owner");
        claims.put("iat", now);
        claims.put("exp", now + 7200);
        return claims;
    }

    /** Signs the claims with an HMAC; {@code alg} is what the header claims, e.g. HS256. */
    static String sign(String alg, String macAlgorithm, byte[] secret,
            Map<String, Object> claims) throws GeneralSecurityException {
        String unsigned = header(alg) + "." + encode(json(claims));
        Mac mac = Mac.getInstance(macAlgorithm);
        mac.init(new SecretKeySpec(secret, macAlgorithm));
        return unsigned + "." + B64.encodeToString(
                mac.doFinal(unsigned.getBytes(StandardCharsets.US_ASCII)));
    }

    /** A token with {@code alg: none} and an empty signature. */
    static String unsigned(Map<String, Object> claims) {
        return header("none") + "." + encode(json(claims)) + ".";
    }

    /** Keeps header and signature of {@code token} but swaps in other claims. */
    static String withClaims(String token, Map<String, Object> claims) {
        String[] parts = token.split("\\.");
        return parts[0] + "." + encode(json(claims)) + "." + parts[2];
    }

    private static String header(String alg) {
        return encode("{\"alg\":\"" + alg + "\"}");
    }

    private static String encode(String json) {
        return B64.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    // Enough JSON for flat claims: strings are quoted, numbers are written as they are.
    private static String json(Map<String, Object> claims) {
        return claims.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + (e.getValue() instanceof String text
                        ? "\"" + text + "\"" : e.getValue()))
                .collect(Collectors.joining(",", "{", "}"));
    }
}
