package gr.skam.booking.dto;

import gr.skam.booking.entity.Business;

/**
 * Public details of a business, as shown on its booking page.
 *
 * @param slug the URL identifier of the business
 * @param name the display name
 * @param phone the contact phone
 */
public record BusinessResponse(String slug, String name, String phone) {

    /**
     * Copies the public fields of a business.
     *
     * @param business the business to describe; must not be {@code null}
     * @return the response body for that business
     */
    public static BusinessResponse from(Business business) {
        return new BusinessResponse(business.getSlug(), business.getName(),
                business.getPhone());
    }
}
