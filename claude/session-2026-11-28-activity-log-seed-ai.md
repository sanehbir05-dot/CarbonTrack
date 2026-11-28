# Session notes: activity log, seed data and AI (28 Nov 2026)

Branch: `feature/activity-log-seed-ai` (committed, not merged). Owner: Manit. These notes record what was done and decided so a later session (or a teammate) can pick up cold. No secrets are stored here.

## Goal
Make the Activities page a proper log, add real reference data, a deterministic demo dataset and the AI endpoints, so the app can be demoed and then deployed with the work from `ops/aws-deployment`.

## Decisions

| Decision | Choice | Why |
|---|---|---|
| Activities page change | Additive only | Existing behaviour, routes and the original three filters (facility, category, year) must keep working for Saneh and Guransh's code. |
| Demo data | Deterministic, fixed random seed `20260101` | Same data on every run, so tests, screenshots and live demos match. |
| Seeder | Skips when `demo@carbontrack.in` already exists | Restart safe; safe to leave `APP_SEED_ENABLED=true`. |
| Factor values | Placeholders in `V2__seed_reference.sql` | Taken from `docs/MANIT_deploy_integration.md`; must be verified before the numbers are called real. |
| Process | Docs after every phase; stop and report after each phase | Keeps the user in control. |
| Commits | Messages never mention Claude; no unnecessary code | Project rules. |

## What was done

### Phase 0: log-style Activities page
- API (`backend/.../activity`): list filters `scope`, `source`, `from`, `to` (`YYYY-MM`), `q` (facility name), `createdBy`, `sort` (`period`, `facility`, `category`, `scope`, `quantity`, `co2e`, `source`, `created`) and `dir`; `GET /api/activities/summary` (count and total CO2e of all matches); `GET /api/activities/export` (CSV, max 50,000 rows); `POST /api/activities/bulk-delete` (ADMIN only, max 500 ids). `ActivityDto` gained `createdByName`.
- Frontend (`frontend/src/pages/Activities.tsx`, `components/ActivityDetail.tsx`): filter bar, column sorting, totals line, optional columns (factor used, source, logged by), page size 20/50/100, row selection with bulk delete, CSV export, and a record detail modal that spells out the calculation.
- CSV template added at `docs/templates/activity-upload-template.csv`.

### Phase 1: reference data, seeder, AI, smoke test
- `V2__seed_reference.sql`: emission factors for the nine categories (CEA grid factor for electricity for 2023 and 2024, UK DESNZ 2023 for the rest) and the BRONZE, SILVER, GOLD incentive rules (5, 10, 20 percent).
- `seed/DemoDataSeeder` and `DemoDataGenerator`: GreenSteel Industries Ltd, two users, four facilities, the target "20% by 2027", and 874 records from Jan 2023 to Oct 2026 (source `SEED`). Three injected 2025 spikes: Pune diesel July (3.0x), Ludhiana natural gas March (3.0x), Chennai electricity September (2.5x).
- `ai/`: `GET /api/ai/forecast?months` (linear trend with seasonal index and a 95% band, complete months only, needs 12), `GET /api/ai/anomalies?year` (z-score per facility and category, flagged at 2.5, HIGH at 3.5), `POST /api/ai/assistant` (LLM when `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL` are set, otherwise the rule-based `RULES` answer; also falls back on LLM failure).
- `deploy/smoke.sh` run end to end against the local stack.
- `mvnw` made executable in git.

## Problems hit and how they were solved
- **Login returned 403 from the browser.** The browser sends an `Origin` header and `CORS_ALLOWED_ORIGINS` was empty. Fix: run the backend with `CORS_ALLOWED_ORIGINS=http://localhost:5173`.
- **`./mvnw` was not executable** (permission denied). Fixed the file mode and committed it.
- **Docker daemon was not running**, so `docker compose up -d db` failed. Start Docker first.
- **A single outlier in 12 points can never exceed z of about 3.17.** The maximum z-score for n points is (n-1)/sqrt(n), so small groups cannot reach the HIGH threshold of 3.5. Anomaly groups use all years of a facility and category (46 points in the demo data), where the injected spikes are detectable.

## Verification done
- Backend tests: 198 passed, then 205 passed after the later additions.
- Frontend: `tsc` and `npm run build` clean.
- `deploy/smoke.sh` passed against `http://localhost:5173` (frontend dev server proxying to the backend).
- Seeded totals: 874 records; 2023 about 9.71 thousand tCO2e (9,710 t), 2025 about 8.64 thousand tCO2e, change -11.0%, target ON_TRACK, tier SILVER.
- Not done: a person has not reviewed the Activities page in a browser.

## Open items and next steps
- [ ] Phase 2: demo design (stop and report before starting).
- [ ] Phase 3: deployment. Merge `develop` into `ops/aws-deployment`, add GitHub secrets (`EC2_HOST`, `EC2_USER`, `EC2_SSH_KEY`, deploy-only key), register the domain and set HTTPS, change the `deploy.yml` smoke step, deploy, run the live smoke test.
- [ ] Merge `feature/activity-log-seed-ai` into `develop` (needs the user's go-ahead).
- [ ] Verify the factor values in `V2__seed_reference.sql` against CEA and DESNZ; fix through a new migration, never by editing V2.
- [ ] Review the Activities page in a browser.
- [ ] Not built: URL-saved filters and a side drawer for record detail (the detail is a modal).
- [ ] The `createdBy` filter exists in the API but the page has no control for it.

## Rules to keep
- Stop and report after each phase.
- Never run `docker compose down -v` on the server. Never edit an applied Flyway migration.
- Never commit `.env`, keys, tokens or passwords.
