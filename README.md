# booking-system

[![CI](https://github.com/georskamagkoulis/bookingSystem/actions/workflows/ci.yml/badge.svg)](https://github.com/georskamagkoulis/bookingSystem/actions/workflows/ci.yml)

REST API for online appointment booking at small local businesses in Greece: first
barbershops, later hair salons, gyms and 5-a-side pitches.

- Customers book an appointment online.
- Shop owners see and manage their bookings.
- Automatic reminders (email first, SMS later) reduce no-shows.

The booking page itself lives in a separate static site (`barbershop-template`), which
calls this API with `fetch`.

## Tech stack

| Area | Choice |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security) |
| Login | JWT bearer tokens (HS256), checked by Spring Security's OAuth2 resource server |
| Database | H2 in memory for development; PostgreSQL planned for production |
| Build | Maven |
| Quality | Checkstyle, PMD + CPD, SpotBugs + FindSecBugs, JaCoCo |

## Getting started

Requirements: JDK 21 or newer and Maven 3.9+.

The owners' login tokens are signed with a secret key that only the environment provides.
Without it the application refuses to start:

```bash
export BOOKING_JWT_SECRET="$(openssl rand -base64 32)"
mvn spring-boot:run
```

The `dev` profile below needs no key: it makes a random one at every start.

The API starts on `http://localhost:8080`. Check that it is up:

```bash
curl http://localhost:8080/api/health
# {"status":"UP","checkedAt":"2026-01-15T10:00:00Z"}
```

The development database is in memory: it is created at startup and lost on shutdown.

To start with a demo shop (`demo-barber`, three services, split opening hours), use the
`dev` profile:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The `dev` profile also has a demo owner login for `demo-barber`:
`owner@demo-barber.test` with password `demo-barber-2026`. These are public, fake
credentials for local testing only. **Never run a real deployment with the `dev` profile.**

### Calling the API from the booking page (CORS)

Browsers let a page on another origin call the API only if the API allows that origin.
The allowed origins are set with one environment variable, comma separated:

```bash
BOOKING_CORS_ALLOWED_ORIGINS=https://example.github.io
```

Each value is an exact origin: `https://`, a host and an optional port, with no path, no
trailing slash and no query. For a GitHub Pages project site such as
`https://user.github.io/barbershop-template`, the origin is just `https://user.github.io`.
Plain `http://` is accepted only for `localhost`. Anything else, including `*` and `null`
(the origin of pages opened from `file://`), stops the application at startup with a
clear message, instead of failing later in the browser. When the variable is not set, no
other site can call the API. Only `GET` and `POST` with a `Content-Type` header are
allowed, without cookies.

CORS is a browser rule, not access control: `curl` or a script can still call the public
endpoints. Rate limiting is needed before the API goes online.

The `dev` profile allows `http://localhost:5500`. To try the booking form of
`barbershop-template` locally, start the API with the `dev` profile, serve the template on
port 5500 (VS Code Live Server, or `python -m http.server 5500` in its folder) and open
`http://localhost:5500` (not `127.0.0.1`). Opening `index.html` by double click does not
work, because its origin is `null`.

## API

All times are local to the shop (Europe/Athens), in ISO format without a zone.

| Method | Path | Result |
|---|---|---|
| `GET` | `/api/health` | `200` API status |
| `GET` | `/api/businesses/{slug}` | `200` public details of the shop |
| `GET` | `/api/businesses/{slug}/services` | `200` active services, sorted by name |
| `GET` | `/api/businesses/{slug}/services/{id}/slots?date=2026-03-02` | `200` free start times (every 15 minutes) |
| `POST` | `/api/businesses/{slug}/bookings` | `201` the confirmed booking |

Booking request:

```json
{
  "serviceOfferingId": 1,
  "startsAt": "2026-03-02T10:00:00",
  "fullName": "Nikos Papadopoulos",
  "phone": "6912345678",
  "email": "nikos@example.com"
}
```

Errors are [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details:

| Status | When |
|---|---|
| `400` | Malformed JSON or invalid fields; `errors` holds one message per field |
| `404` | Unknown shop, or a service that is inactive or belongs to another shop |
| `409` | The slot overlaps an existing booking |
| `422` | The start is in the past, or the appointment does not fit in the opening hours |

### Owner endpoints

Owners log in with email and password and get a token (JWT) that lasts 2 hours. Every
owner request sends it in the `Authorization` header. The shop always comes from the
token, never from the URL, so an owner can only see and change their own shop's bookings.

| Method | Path | Result |
|---|---|---|
| `POST` | `/api/auth/login` | `200` `{"token": "...", "expiresAt": "..."}`; `401` for any wrong login |
| `GET` | `/api/owner/bookings?date=2026-03-02` | `200` that day's bookings, cancelled ones included, with customer contact details |
| `POST` | `/api/owner/bookings/{id}/cancel` | `200` the cancelled booking; `404` if it is not your shop's; `422` if it has already started |

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"owner@demo-barber.test","password":"demo-barber-2026"}' | jq -r .token)
curl -H "Authorization: Bearer $TOKEN" 'http://localhost:8080/api/owner/bookings?date=2026-03-02'
```

A missing, expired or invalid token gets `401`; a valid token without owner rights gets
`403`. Both answers are problem details and never say why the token failed. There is no
public sign-up: owner accounts are created by the operator. The owner endpoints have no
CORS rules yet, so the booking page cannot call them from a browser.

Tokens are checked against the database on every request: disabling an account, or
revoking its tokens, takes effect immediately, before the token expires. If the signing
key ever leaks, set a new `BOOKING_JWT_SECRET` and restart: every token issued so far
stops working and owners log in again.

Login has no rate limiting yet, and every attempt costs a BCrypt check. Limits per IP
and per email are required before the API goes online (stage 7).

## Quality checks

One command runs every check, locally and in CI:

```bash
mvn -B -ntp verify
```

| Tool | Checks | Config |
|---|---|---|
| Checkstyle | Style, naming, Javadoc | `config/checkstyle/checkstyle.xml` |
| PMD + CPD | Design (SOLID, Law of Demeter as warning), best practices, duplicated code | `config/pmd/ruleset.xml` |
| SpotBugs + FindSecBugs | Bugs and security issues in bytecode | `config/spotbugs/exclude.xml` |
| JUnit 5 | Unit, web-slice and JPA tests | `src/test` |
| JaCoCo | At least 60% line coverage | `pom.xml` |

Any violation fails the build. GitHub Actions (`.github/workflows/ci.yml`) runs the same
command on every push and pull request, together with CodeQL and dependency review.
The code style rules are described in [`docs/CODE_STYLE.md`](docs/CODE_STYLE.md).

## Project structure

Packages follow the layers: a request goes down from `controller` to `service` to
`repository`, and each layer talks only to the one below it.

```
src/main/java/gr/skam/booking/
├── BookingSystemApplication.java   Entry point
├── config/        Spring setup
│   ├── TimeConfig            The one Clock every time calculation uses (Europe/Athens)
│   ├── CorsProperties        Which web pages may call the public API from a browser
│   ├── SecurityConfig        Who may call which endpoint; CORS rules; password hashing
│   ├── JwtProperties         Token key and lifetime, checked at startup
│   ├── JwtConfig             Signs and checks tokens (algorithm, expiry, issuer, claims)
│   ├── TokenIssuer           Builds the token handed out at login
│   ├── TokenClaims           Claim names shared by issuer and checker
│   ├── OwnerTokenConverter   Checks the owner account in the database on every request
│   ├── OwnerPrincipal        The logged-in owner: owner id and business id
│   └── ProblemResponses      The security layer's 401 and 403 answers
├── controller/    HTTP only: URLs, JSON, status codes
│   ├── HealthController       GET /api/health
│   ├── CatalogController      Public shop details and services
│   ├── BookingController      Public free slots and new bookings
│   ├── AuthController         Owner login
│   ├── OwnerBookingController Owner's list and cancel
│   └── ApiExceptionHandler    Exceptions → problem details (400/401/404/409/422)
├── service/       Business rules, one transaction per public method
│   ├── CatalogService / DefaultCatalogService
│   ├── BookingService / DefaultBookingService            Free slots, overlaps, opening hours
│   ├── AuthService / DefaultAuthService                  Login and owner accounts
│   ├── OwnerBookingService / DefaultOwnerBookingService  Owner's view, always per business
│   └── ShopLookup             Shared "find the shop or 404"
├── repository/    Spring Data JPA queries, always scoped to one business
├── entity/        Business, ServiceOffering, OpeningHours, Customer, Booking,
│                  BookingStatus, OwnerAccount
├── dto/           Request and response records (no entity ever leaves the API)
└── exception/     ResourceNotFound (404), BookingConflict (409), InvalidBooking (422),
                   InvalidCredentials (401)

src/main/resources/
├── application.properties       Settings; secrets only from environment variables
├── application-dev.properties   "dev" profile: demo data, localhost CORS, random token key
└── dev-data.sql                 Demo shop, services, opening hours and owner login
```

### How a request flows

Public booking, `POST /api/businesses/demo-barber/bookings`:

1. Spring Security (`SecurityConfig`) lets it through: it is a public endpoint.
2. `BookingController` turns the JSON into a `BookingRequest`; Bean Validation checks it
   (400 if a field is wrong).
3. `DefaultBookingService.book` locks the shop's row, checks the start is in the future,
   inside opening hours and free, then saves the `Customer` and `Booking`.
4. A rule that fails throws a custom exception; `ApiExceptionHandler` turns it into a
   problem detail (404, 409 or 422). Success returns 201 with a `BookingResponse`.

Owner request, `GET /api/owner/bookings?date=...` with `Authorization: Bearer <token>`:

1. Spring Security reads the token; `JwtConfig`'s decoder checks signature, algorithm,
   expiry, issuer and claims (401 if any fails).
2. `OwnerTokenConverter` loads the `OwnerAccount` and checks it is enabled, still manages
   that business and the token was not revoked; it creates the `OwnerPrincipal`.
3. `SecurityConfig` requires the owner scope (403 without it).
4. `OwnerBookingController` passes `OwnerPrincipal.businessId()` to
   `OwnerBookingService`, which queries only that business's bookings.

### Tests

```
src/test/java/gr/skam/booking/
├── entity/       OwnerAccountTest: token revocation rules
├── repository/   RepositoryTest: queries against H2
├── service/      Booking rules against H2 with a fixed clock
├── config/       Startup checks of CORS and JWT settings; WebSecurityTestConfig for web tests
├── controller/   Web layer with mocked services: JSON, statuses, CORS, every token check
└── OwnerFlowIntegrationTest   The whole app: login, owner endpoints, shop isolation
```

## Roadmap

- [x] 1. Setup: Spring Boot, quality checks, health endpoint
- [x] 2. Data model: entities, repositories, DTOs
- [x] 3. Booking logic: available slots, no overlaps, validation, error handling
- [x] 4. Booking page: the `barbershop-template` form calls the API (CORS)
- [x] 5. Owner login: Spring Security with JWT, booking management
- [ ] 6. Reminders: email 24 hours before, with `@Scheduled`
- [ ] 7. Deploy: PostgreSQL, hosting, first real shop
