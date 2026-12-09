-- Demo shop for local development only (profile "dev"). Fake data, no real people.
-- Service names match the booking form of barbershop-template, which finds each id by name.
INSERT INTO business (name, slug, phone)
VALUES ('Demo Barber', 'demo-barber', '2100000000');

INSERT INTO service_offering (business_id, name, duration_minutes, price_cents, active)
SELECT id, 'Ανδρικό κούρεμα', 30, 1200, TRUE FROM business WHERE slug = 'demo-barber';
INSERT INTO service_offering (business_id, name, duration_minutes, price_cents, active)
SELECT id, 'Γενειάδα', 20, 800, TRUE FROM business WHERE slug = 'demo-barber';
INSERT INTO service_offering (business_id, name, duration_minutes, price_cents, active)
SELECT id, 'Κούρεμα και γενειάδα', 45, 1800, TRUE FROM business WHERE slug = 'demo-barber';

-- Monday to Saturday mornings; split schedule with evenings on Tue, Thu and Fri.
INSERT INTO opening_hours (business_id, day_of_week, opens_at, closes_at)
SELECT b.id, d.weekday, TIME '09:00:00', TIME '14:00:00'
FROM business b,
     (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY'),
             ('SATURDAY')) AS d(weekday)
WHERE b.slug = 'demo-barber';
INSERT INTO opening_hours (business_id, day_of_week, opens_at, closes_at)
SELECT b.id, d.weekday, TIME '17:00:00', TIME '21:00:00'
FROM business b, (VALUES ('TUESDAY'), ('THURSDAY'), ('FRIDAY')) AS d(weekday)
WHERE b.slug = 'demo-barber';

-- Demo owner login, dev only: owner@demo-barber.test / demo-barber-2026 (see README).
-- The hash was made with the application's own PasswordEncoder (BCrypt, cost 10).
INSERT INTO owner_account (business_id, email, password_hash, enabled, tokens_valid_from)
SELECT id, 'owner@demo-barber.test',
       '{bcrypt}$2a$10$hqHXWSfcWIjKhD8LIxFs6eouMTRRWwhGVHfqUdx1A7ZVRvlwoxP7a',
       TRUE, TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00:00'
FROM business WHERE slug = 'demo-barber';
