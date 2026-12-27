-- Demo data for local dashboard development and screenshots. NEVER run against the hosted database.
--   psql -U flakyradar -d flakyradar -f scripts/demo-data.sql      (after the API has created the schema)
--
-- 40 nightly runs over 40 days for the real SauceDemo test names, each test with its own per-attempt failure
-- probability, retries up to 2, and failure signatures per test. Deterministic (setseed), so screenshots are
-- reproducible. Wipes the analytics tables first.

TRUNCATE test_execution, test_run, test_case, failure_signature RESTART IDENTITY CASCADE;

SELECT setseed(0.42);

CREATE TEMP TABLE demo_test (method text, class text, p_fail float8, broken_from int, category text,
                             exception text, message text, frame text, synthetic boolean);
INSERT INTO demo_test VALUES
  ('validLogin',                 'LoginTest',     0.00, NULL, NULL, NULL, NULL, NULL, false),
  ('lockedOutUserSeesError',     'LoginTest',     0.00, NULL, NULL, NULL, NULL, NULL, false),
  ('sortByPriceLowToHigh',       'InventoryTest', 0.12, NULL, 'STALE_ELEMENT',
     'org.openqa.selenium.StaleElementReferenceException', 'stale element reference: stale element not found in the current frame',
     'pages.InventoryPage.sortBy', false),
  ('addAllItemsUpdatesBadge',    'InventoryTest', 0.03, NULL, 'TIMEOUT',
     'org.openqa.selenium.TimeoutException', 'expected condition failed: waiting for text <STR> to be present in element (tried for <N> second(s))',
     'pages.InventoryPage.badgeCount', false),
  ('removeItemFromCart',         'CartTest',      0.00, NULL, NULL, NULL, NULL, NULL, false),
  ('cartKeepsItemsAfterReload',  'CartTest',      0.06, NULL, 'STALE_ELEMENT',
     'org.openqa.selenium.StaleElementReferenceException', 'stale element reference: stale element not found in the current frame',
     'pages.CartPage.items', false),
  ('completeOrder',              'CheckoutTest',  0.22, NULL, 'TIMEOUT',
     'org.openqa.selenium.TimeoutException', 'expected condition failed: waiting for visibility of by.id: <STR> (tried for <N> second(s))',
     'pages.CheckoutOverviewPage.finish', false),
  ('missingPostcodeShowsError',  'CheckoutTest',  0.00, 35,   'ASSERTION',
     'java.lang.AssertionError', 'expected [error: postal code is required] but found [error: zip code is required]',
     'tests.CheckoutTest.missingPostcodeShowsError', false),
  ('flakyP40',                   'SyntheticFlakinessTest', 0.40, NULL, 'ASSERTION',
     'java.lang.AssertionError', 'synthetic failure: flakyp40 fails each attempt with p=<N> (attempt <N>, draw <N>)',
     'synthetic.SyntheticFlakinessTest.flakyP40', true);

INSERT INTO test_case (class_name, method_name, synthetic)
SELECT 'io.github.anmolpurwar.flakyradar.e2e.' || CASE WHEN synthetic THEN 'synthetic.' ELSE 'tests.' END || class,
       method, synthetic
FROM demo_test;

INSERT INTO failure_signature (fingerprint, exception_type, normalized_message, top_app_frame, category)
SELECT DISTINCT ON (exception, message, frame)
       encode(sha256(convert_to(exception || message || frame, 'UTF8')), 'hex'), exception, message,
       'io.github.anmolpurwar.flakyradar.e2e.' || frame, category
FROM demo_test WHERE category IS NOT NULL;

INSERT INTO test_run (run_uuid, request_hash, ci_run_id, trigger, git_sha, branch, environment, browser,
                      parallel_threads, max_retries, started_at, finished_at)
SELECT gen_random_uuid(), repeat('0', 64), (50000000000 + g)::text, 'nightly',
       substr(md5(g::text), 1, 40), 'main', 'saucedemo', 'chrome', 4, 2,
       timestamptz '2026-11-17 02:17Z' + (g - 1) * interval '1 day',
       timestamptz '2026-11-17 02:21Z' + (g - 1) * interval '1 day'
FROM generate_series(1, 40) g;

-- A newer test that has only been in the suite for the last 6 runs (shows INSUFFICIENT_DATA)
INSERT INTO test_case (class_name, method_name) VALUES ('io.github.anmolpurwar.flakyradar.e2e.tests.ProductDetailTest', 'backButtonReturnsToInventory');

DO $$
DECLARE
  r record; t record; attempt int; failed boolean; sig bigint; tc bigint;
BEGIN
  FOR r IN SELECT id, started_at, row_number() OVER (ORDER BY started_at) AS n FROM test_run LOOP
    FOR t IN SELECT * FROM demo_test LOOP
      SELECT id INTO tc FROM test_case WHERE method_name = t.method;
      SELECT id INTO sig FROM failure_signature
        WHERE exception_type = t.exception AND normalized_message = t.message;
      attempt := 1;
      LOOP
        failed := (t.broken_from IS NOT NULL AND r.n >= t.broken_from) OR random() < t.p_fail;
        INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at, duration_ms,
                                    thread_name, failure_signature_id, raw_exception, run_started_at)
        VALUES (r.id, tc, attempt, CASE WHEN failed THEN 'FAILED' ELSE 'PASSED' END,
                r.started_at + (attempt * interval '20 seconds'),
                CASE WHEN failed THEN 10000 + (random() * 6000)::int ELSE 2500 + (random() * 3000)::int END,
                'TestNG-' || (1 + (random() * 3)::int), CASE WHEN failed THEN sig END,
                CASE WHEN failed THEN t.exception END, r.started_at);
        EXIT WHEN NOT failed OR attempt = 3;
        attempt := attempt + 1;
      END LOOP;
    END LOOP;
    IF r.n > 34 THEN
      SELECT id INTO tc FROM test_case WHERE method_name = 'backButtonReturnsToInventory';
      INSERT INTO test_execution (run_id, test_case_id, attempt_number, status, started_at, duration_ms, run_started_at)
      VALUES (r.id, tc, 1, 'PASSED', r.started_at, 3100, r.started_at);
    END IF;
  END LOOP;
END $$;

VACUUM ANALYZE test_run, test_case, failure_signature, test_execution;
