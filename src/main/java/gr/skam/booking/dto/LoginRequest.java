package gr.skam.booking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * An owner's email and password, sent to log in.
 *
 * <p>The password limit is generous here; the 72-byte limit of BCrypt is checked in the
 * service, because Greek letters take two bytes each and a length in characters cannot
 * express it.
 *
 * @param email the login email, in any letter case
 * @param password the password as typed
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 128) String password) {

    /**
     * Describes the request without the password, so it never ends up in a log.
     *
     * @return the email and a placeholder for the password
     */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}
