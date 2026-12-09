package gr.skam.booking.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Web pages that may call the API from another origin, read from {@code booking.cors.*}.
 *
 * <p>Each entry is an exact origin such as {@code https://example.github.io}: scheme, host
 * and optional port, nothing else. Browsers send the {@code Origin} header in exactly that
 * form, so a value with a path would never match; it is rejected at startup instead of
 * failing silently in the browser. An empty list allows no cross-origin calls at all,
 * which is the safe default when the variable is not set.
 *
 * @param allowedOrigins the origins allowed to call {@code /api/**}; {@code null} means
 *                       none. The list is an unmodifiable copy.
 */
@ConfigurationProperties("booking.cors")
record CorsProperties(List<String> allowedOrigins) {

    /** The only host that may use plain {@code http}: its traffic never leaves the machine. */
    private static final String LOCAL_HOST = "localhost";

    /**
     * Copies the origins and rejects any value that is not one exact, safe origin.
     *
     * <p>This also rejects {@code *} and {@code null}: the first would open the API to every
     * site, and the second is the origin of {@code file://} pages and sandboxed frames.
     *
     * @throws IllegalArgumentException if an origin is not {@code scheme://host[:port]}, or
     *         uses {@code http} for a host other than {@code localhost}
     */
    CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        allowedOrigins.forEach(CorsProperties::requireExactOrigin);
    }

    private static void requireExactOrigin(String origin) {
        URI uri = parse(origin);
        boolean bareOrigin = uri.getHost() != null
                && uri.getRawUserInfo() == null
                && uri.getRawPath().isEmpty()
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null;
        if (!bareOrigin || !allowedScheme(uri)) {
            throw invalid(origin);
        }
    }

    private static boolean allowedScheme(URI uri) {
        // A page served over plain http can be rewritten on the network, so production
        // pages must use https; only the developer's own machine is exempt.
        return "https".equals(uri.getScheme())
                || "http".equals(uri.getScheme()) && LOCAL_HOST.equals(uri.getHost());
    }

    private static URI parse(String origin) {
        try {
            return new URI(origin);
        } catch (URISyntaxException e) {
            IllegalArgumentException error = invalid(origin);
            error.initCause(e);
            throw error;
        }
    }

    private static IllegalArgumentException invalid(String origin) {
        return new IllegalArgumentException("booking.cors.allowed-origins must hold exact "
                + "origins such as https://example.github.io (http only for localhost), "
                + "but got: " + origin);
    }
}
