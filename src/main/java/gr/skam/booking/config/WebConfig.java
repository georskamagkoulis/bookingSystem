package gr.skam.booking.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets the shop's booking page, hosted on another origin, call the public API.
 *
 * <p>Only the methods and headers the booking form needs are allowed, and no credentials:
 * the public endpoints use no cookies, so a browser never sends any to them.
 */
@Configuration
@EnableConfigurationProperties(CorsProperties.class)
class WebConfig implements WebMvcConfigurer {

    /** How long a browser may cache a preflight answer before asking again. */
    private static final Duration PREFLIGHT_CACHE = Duration.ofHours(1);

    private final CorsProperties cors;

    WebConfig(CorsProperties cors) {
        this.cors = cors;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // combine() replaces the registration's permissive defaults ("*" origins and
        // headers) with these explicit lists.
        registry.addMapping("/api/**").combine(apiCorsRules());
    }

    private CorsConfiguration apiCorsRules() {
        CorsConfiguration rules = new CorsConfiguration();
        rules.setAllowedOrigins(cors.allowedOrigins());
        rules.setAllowedMethods(List.of(HttpMethod.GET.name(), HttpMethod.POST.name()));
        rules.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE));
        rules.setAllowCredentials(false);
        rules.setMaxAge(PREFLIGHT_CACHE);
        return rules;
    }
}
