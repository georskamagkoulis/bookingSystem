package gr.skam.booking.dto;

import gr.skam.booking.entity.ServiceOffering;

/**
 * One bookable offering, as listed on a booking page.
 *
 * @param id the id to send back when booking this offering
 * @param name the name shown to customers
 * @param durationMinutes how long one appointment lasts, in minutes
 * @param priceCents the price in euro cents
 */
public record ServiceOfferingResponse(long id, String name, int durationMinutes,
        long priceCents) {

    /**
     * Copies the public fields of a saved offering.
     *
     * @param offering the offering to describe; must be saved, so that it has an id
     * @return the response body for that offering
     */
    public static ServiceOfferingResponse from(ServiceOffering offering) {
        return new ServiceOfferingResponse(offering.getId(), offering.getName(),
                offering.getDurationMinutes(), offering.getPriceCents());
    }
}
