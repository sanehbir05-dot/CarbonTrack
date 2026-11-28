# Seed data snapshot

A readable copy of what the demo seeder (`backend/src/main/java/com/carbontrack/seed/`) and migration `V2__seed_reference.sql` put in a fresh database. It is fictional. It is an export for reading, not an input: the app never loads these files.

| File | Contents |
|---|---|
| `company.csv` | GreenSteel Industries Ltd (fictional), baseline year 2023 |
| `users.csv` | Demo ADMIN and ANALYST (password `Demo@1234`; hashes are not exported) |
| `facilities.csv` | Pune Plant, Ludhiana Plant, Gurugram HQ, Chennai Warehouse |
| `emission_factors.csv` | Placeholder factors, not yet verified against CEA / UK DESNZ |
| `incentive_rules.csv` | Simulated BRONZE / SILVER / GOLD tiers |
| `targets.csv` | "20% by 2027" from baseline 2023 |
| `activity_records.csv` | 874 monthly records, Jan 2023 to Oct 2026, with the factor and CO2e stored on each |

Quantities come from `DemoDataGenerator`: base × seasonality × yearly trend × noise, fixed random seed `20260101`, plus three spikes in 2025 (Pune Plant diesel Jul, Ludhiana Plant natural gas Mar, Chennai Warehouse electricity Sep).

To refresh this folder after changing the seeder, reset the local database, start the backend with `APP_SEED_ENABLED=true`, and re-export with `psql \copy` as above.
