package gr.skam.booking.service;

import gr.skam.booking.dto.CancellationResponse;
import gr.skam.booking.exception.ResourceNotFoundException;

/**
 * Lets a customer cancel their own booking with the secret link from the reminder email.
 *
 * <p>The token is the only proof: there is no login. A token opens a booking only while
 * that booking is confirmed and has not started. Cancelling, by the customer or the
 * owner, deletes the stored hash, and a started appointment can no longer be cancelled,
 * so after either the link is dead. Every token that opens nothing (unknown, malformed,
 * replaced by a newer reminder, used, expired) is reported in exactly the same way, so
 * the answers tell nothing about which tokens exist or what happened to their booking.
 */
public interface CustomerCancellationService {

    /**
     * Shows which booking a token opens, without changing anything.
     *
     * @param token the token from the cancel link
     * @return the shop, service, start and status of the booking
     * @throws ResourceNotFoundException if the token opens no confirmed, not yet started
     *         booking
     */
    CancellationResponse find(String token);

    /**
     * Cancels the booking a token opens, frees its slot and makes the token unusable.
     *
     * <p>Not repeatable: a second call with the same token gets the 404 of an unknown
     * token, because the first one deleted the hash.
     *
     * @param token the token from the cancel link
     * @return the booking after the change
     * @throws ResourceNotFoundException if the token opens no confirmed, not yet started
     *         booking
     */
    CancellationResponse cancel(String token);
}
