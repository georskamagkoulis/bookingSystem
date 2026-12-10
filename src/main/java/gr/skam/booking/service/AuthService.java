package gr.skam.booking.service;

import gr.skam.booking.dto.LoginRequest;
import gr.skam.booking.dto.LoginResponse;
import gr.skam.booking.exception.InvalidCredentialsException;

/** Owner login: checks credentials and hands out tokens. */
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
}
