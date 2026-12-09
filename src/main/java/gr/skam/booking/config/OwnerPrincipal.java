package gr.skam.booking.config;

/**
 * The logged-in owner of a request, as checked against the token and the database.
 *
 * <p>Controllers receive it with {@code @AuthenticationPrincipal}. The business id here is
 * the only one owner endpoints may use: it never comes from the URL or the request body.
 *
 * @param ownerId the id of the owner's account
 * @param businessId the id of the business the owner manages
 */
public record OwnerPrincipal(long ownerId, long businessId) {
}
