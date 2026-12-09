package gr.skam.booking.service;

import java.util.List;

import gr.skam.booking.dto.BusinessResponse;
import gr.skam.booking.dto.ServiceOfferingResponse;
import gr.skam.booking.exception.ResourceNotFoundException;

/** Read-only public information about a business, for its booking page. */
public interface CatalogService {

    /**
     * Returns the public details of a business.
     *
     * @param slug the URL identifier of the business
     * @return the business details
     * @throws ResourceNotFoundException if no business has this slug
     */
    BusinessResponse business(String slug);

    /**
     * Lists what a business currently offers.
     *
     * @param slug the URL identifier of the business
     * @return the active offerings sorted by name; empty if there are none
     * @throws ResourceNotFoundException if no business has this slug
     */
    List<ServiceOfferingResponse> offerings(String slug);
}
