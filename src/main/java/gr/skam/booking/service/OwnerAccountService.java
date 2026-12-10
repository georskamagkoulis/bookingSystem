package gr.skam.booking.service;

import gr.skam.booking.exception.ResourceNotFoundException;

/** Creating owner accounts, an operator task that has no HTTP endpoint. */
public interface OwnerAccountService {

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
