package gr.skam.booking.controller;

import java.util.List;

import gr.skam.booking.dto.BusinessResponse;
import gr.skam.booking.dto.ServiceOfferingResponse;
import gr.skam.booking.service.CatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, read-only endpoints that describe a business for its booking page.
 *
 * <p>Unknown slugs end in a 404 through {@link ApiExceptionHandler}.
 */
@RestController
@RequestMapping("/api/businesses/{slug}")
class CatalogController {

    private final CatalogService catalog;

    CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    /**
     * Returns the public details of a business.
     *
     * @param slug the URL identifier of the business
     * @return name, slug and phone of the business
     */
    @GetMapping
    BusinessResponse business(@PathVariable String slug) {
        return catalog.business(slug);
    }

    /**
     * Lists the offerings a customer can book.
     *
     * @param slug the URL identifier of the business
     * @return the active offerings sorted by name
     */
    @GetMapping("/services")
    List<ServiceOfferingResponse> offerings(@PathVariable String slug) {
        return catalog.offerings(slug);
    }
}
