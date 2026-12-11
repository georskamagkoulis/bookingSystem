package gr.skam.booking.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * What the cancel page sends: the secret token it read from its URL fragment.
 *
 * <p>The token travels in the JSON body, never in the URL, so proxies and access logs
 * on the way to the API never record it.
 *
 * @param token the 43-character Base64url token from the reminder's cancel link
 */
public record CancellationRequest(
        @NotNull
        @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "must be a cancel token")
        String token) {

    /**
     * Describes the request without the token, so a log line or test failure that
     * mentions it cannot leak a working link.
     *
     * @return always {@code "CancellationRequest[token=***]"}
     */
    @Override
    public String toString() {
        return "CancellationRequest[token=***]";
    }
}
