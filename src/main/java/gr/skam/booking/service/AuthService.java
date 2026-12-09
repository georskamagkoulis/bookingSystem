package gr.skam.booking.service;

import gr.skam.booking.dto.LoginRequest;
import gr.skam.booking.dto.LoginResponse;
import gr.skam.booking.exception.InvalidCredentialsException;
import gr.skam.booking.exception.ResourceNotFoundException;

/** Owner accounts: logging in and creating new ones. */
public interface AuthService {

    /**
     * Checks an owner's email and password and hands out a login token.
     *
     * <p>Every failure looks the same from outside (same exception, message and roughly
     * the same time), so the API does not reveal which emails have accounts.
     *
     * @param request the email, in any letter case, and the password
     * @return the signed token and when it expires
     * @throws InvalidCredentialsException if the email is unknown, the password is wrong,
     *         or the account is disabled
     */
    LoginResponse login(LoginRequest request);

    /**
     * Creates an owner account for an existing business.
     *
     * <p>For the operator only: there is no public sign-up and no HTTP endpoint; a one-shot
     * admin command for production will call it (roadmap stage 7). The password is stored
     * as a BCrypt hash and is never logged.
     *
     * @param slug the URL identifier of the business
     * @param email the login email; stored trimmed and in lower case
     * @param password the initial password: at least 12 characters and at most 72 bytes
     *                 in UTF-8, the most BCrypt can use
     * @throws ResourceNotFoundException if no business has this slug
     * @throws IllegalArgumentException if the password length is outside the limits or
     *         the email is already used, also when another call takes it at the same time
     */
    void createOwner(String slug, String email, String password);
}
