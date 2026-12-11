package gr.skam.booking.controller;

import gr.skam.booking.dto.CancellationRequest;
import gr.skam.booking.dto.CancellationResponse;
import gr.skam.booking.service.CustomerCancellationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoints behind the cancel link of the reminder email.
 *
 * <p>The link opens a page of the booking site, which reads the token from its URL
 * fragment and sends it here in a JSON body: never in the URL, where proxies and access
 * logs would record it. Both endpoints are {@code POST}, so a mail scanner or link
 * preview that fetches links with {@code GET} can neither read nor cancel anything; only
 * {@code /cancel} changes data.
 *
 * <p>A body without a token, or with a value that cannot be a token, gets 400: the token
 * format is public, so this says nothing about which tokens exist. A well-formed token
 * that opens no cancellable booking gets the same 404 in every case.
 */
@RestController
@RequestMapping("/api/public/cancellations")
class CancellationController {

    private final CustomerCancellationService cancellations;

    CancellationController(CustomerCancellationService cancellations) {
        this.cancellations = cancellations;
    }

    /**
     * Shows the booking a token opens, without changing it.
     *
     * @param request the token; checked by Bean Validation before this method runs
     * @return the shop, service and start; 404 if the token opens no cancellable booking
     */
    @PostMapping("/lookup")
    CancellationResponse lookup(@Valid @RequestBody CancellationRequest request) {
        return cancellations.find(request.token());
    }

    /**
     * Cancels the booking a token opens.
     *
     * @param request the token; checked by Bean Validation before this method runs
     * @return the cancelled booking; 404 if the token opens no cancellable booking
     */
    @PostMapping("/cancel")
    CancellationResponse cancel(@Valid @RequestBody CancellationRequest request) {
        return cancellations.cancel(request.token());
    }
}
