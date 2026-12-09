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
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Validation) |
| Database | H2 in memory for development; PostgreSQL planned for production |
| Build | Maven |
| Quality | Checkstyle, PMD + CPD, SpotBugs + FindSecBugs, JaCoCo |

## Getting started

Requirements: JDK 21 or newer and Maven 3.9+.

```bash
mvn spring-boot:run
```

The API starts on `http://localhost:8080`. Check that it is up:

```bash
curl http://localhost:8080/api/health
# {"status":"UP","checkedAt":"2026-01-15T10:00:00Z"}
```

The development database is in memory: it is created at startup and lost on shutdown.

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

```
src/main/java/gr/skam/booking/
├── config/       Spring configuration (e.g. the shared Clock)
├── controller/   HTTP endpoints
├── dto/          Request and response records
├── entity/       JPA entities: Business, ServiceOffering, Customer, Booking
└── repository/   Spring Data repositories, always scoped to one business
```

## Roadmap

- [x] 1. Setup: Spring Boot, quality checks, health endpoint
- [x] 2. Data model: entities, repositories, DTOs
- [ ] 3. Booking logic: available slots, no overlaps, validation, error handling
- [ ] 4. Booking page: the `barbershop-template` form calls the API (CORS)
- [ ] 5. Owner login: Spring Security with JWT, booking management
- [ ] 6. Reminders: email 24 hours before, with `@Scheduled`
- [ ] 7. Deploy: PostgreSQL, hosting, first real shop
