package gr.skam.booking.dto;

import java.time.Instant;

/**
 * The token an owner gets after logging in.
 *
 * @param token the signed JWT; send it as {@code Authorization: Bearer <token>}
 * @param expiresAt when the token stops working, in UTC; log in again after it
 */
public record LoginResponse(String token, Instant expiresAt) {

    /**
     * Describes the response without the token, so it never ends up in a log.
     *
     * @return the expiry and a placeholder for the token
     */
    @Override
    public String toString() {
        return "LoginResponse[token=***, expiresAt=" + expiresAt + "]";
    }
}
