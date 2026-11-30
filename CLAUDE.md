# CarbonTrack: working notes for Claude

Keep this file current as work progresses. Update the "Progress" and "Decisions" sections whenever a step is finished or a choice is made.

## Project
Carbon emission tracking platform for Indian companies. React frontend, Spring Boot 3 / Java 21 backend, PostgreSQL 16. Full spec and API contract: `docs/` (see `docs/MANIT_deploy_integration.md` for deployment, with the shared contract in its appendix). README.md has the overview.

Team: Saneh (frontend), Guransh (backend), Manit (deployment, CI/CD, seed data, AI endpoints).

## Session notes
Per-session notes live in `claude/` (index: `claude/README.md`). Read the latest file there at the start of a session, and add a new `claude/session-YYYY-MM-DD-<topic>.md` when a session ends. Never put secrets in them.

## Branches
- `main`: deployable; pushing to it triggers `deploy.yml`.
- `develop`: integration branch. It now has the backend (Spring Boot) and the frontend (React + TypeScript).
- `feature/activity-log-seed-ai`: current work branch (log-style activity page, reference data, demo seeder, AI endpoints). Pushed; PR #6 into `develop` is open (not merged).
- `feature/frontend-prototype`: Saneh's earlier frontend prototype (merged work now lives in `develop`).
- `ops/aws-deployment`: deployment work. PR into `develop` was opened. It still needs `develop` merged into it before the pipeline can build the real app. Do not commit deployment work directly to `develop`.

## Deployment target (decided)
- One AWS EC2 instance (Ubuntu 24.04, t3.small), Docker Compose with `db`, `backend`, `web` (Nginx). Only `web` publishes ports (80, 443).
- Images built in GitHub Actions, pushed to GHCR, pulled on the server over SSH.
- Domain via Route 53 with HTTPS (Let's Encrypt). No domain yet.
- Budget: AWS free tier plus about $100 credits; estimate $22-25/month.
- Server folder: `/opt/carbontrack` (compose file and real `.env`, never committed).
- GitHub secrets (deploy uses Session Manager, not SSH; see `deploy/README.md` section 3): `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (dedicated IAM deploy user), `EC2_INSTANCE_ID`, `EC2_HOST` (`carbont.duckdns.org`, smoke test only). Not yet added: needs a repo admin.

- Server access: instance launched without a key pair; Session Manager (browser terminal, `ssm-user`) works via IAM role `carbontrack-ec2-ssm`. User then asked to ALSO have SSH (multi-line paste breaks in Session Manager): add own ed25519 public key (`~/.ssh/carbontrack_ed25519`) to `/home/ubuntu/.ssh/authorized_keys` and open port 22 to My IP only. Keep Session Manager as a backup. Open question: `deploy.yml` currently deploys over SSH using `EC2_SSH_KEY`; decide later between a separate deploy-only key (port 22 open) or switching the deploy step to SSM.

- **Moved (2026-11-30) to a c7i-flex.large server** (3.7 GiB RAM, Ubuntu 26.04, `43.204.2.203`, Session Manager only, images built on the server from `/opt/carbontrack/repo`, branch `ops/aws-deployment`). Compose: `docker compose -p carbontrack --env-file /opt/carbontrack/.env -f deploy/docker-compose.prod.yml -f deploy/docker-compose.build.yml up -d --build` (run `sudo`, from the repo folder). Plan and steps: `deploy/NEW_SERVER_PLAN.md`. The server also holds a stopped ClassSight stack (another project, `/home/ubuntu/ClassSight/deployment`, containers and volumes kept); do not delete it. In Session Manager `$USER` is `root`, so use `ssm-user` or `id -un`.

## Known conditions
- `deploy.yml` smoke step uses `https://$EC2_HOST`. It only works once a domain with HTTPS exists. Until then run `bash deploy/smoke.sh http://<elastic-ip>` by hand. **TODO: change the smoke step when the domain is set.**
- `backend/pom.xml` and `frontend/package.json` now exist on this branch, so the CI jobs in `ci.yml` actually run (they only skip when those files are missing).
- `backend/mvnw` is now executable (mode fixed in git).
- Local run needs `CORS_ALLOWED_ORIGINS=http://localhost:5173` (the browser sends an `Origin` header on login; with the variable empty the backend answers 403) and `JWT_ALLOW_DEV_SECRET=true` (local only, never on a server). `APP_SEED_ENABLED=true` creates the demo company. Postgres: `docker compose up -d db` (the Docker daemon must be running).
- Frontend Dockerfile builds from the repo root: `docker build -f frontend/Dockerfile .`
- Factor values in `backend/src/main/resources/db/migration/V2__seed_reference.sql` are approximate placeholders. Verify against CEA and DESNZ/UK Government editions before presenting numbers as real.
- Never run `docker compose down -v` on the server. Never edit an applied Flyway migration.

## Progress
- [x] Plan agreed (`~/.claude/plans/so-i-want-to-tranquil-canyon.md`)
- [x] Branch `ops/aws-deployment` created and pushed
- [x] Scaffolding committed: Dockerfiles, nginx.conf, prod compose, .env.example, smoke.sh, ci.yml, deploy.yml, deploy/README.md
- [x] AWS account: MFA, IAM admin user, budget alert, region chosen (user confirmed steps 1-3)
- [x] EC2 launched (Session Manager access works), Elastic IP attached
- [x] Swap (2 GB, in /etc/fstab) and /opt/carbontrack (owner ssm-user) done
- [x] Docker 29.10.0 and Compose v5.8.0 installed and verified (hello-world ran)
- Note: Session Manager terminal mangles multi-line pastes; give the user single-line or `&&`-chained commands.
- [x] SSH works: `ssh -i ~/.ssh/carbontrack_ed25519 ubuntu@15.252.44.221` (port 22 open to My IP only; Session Manager still works as backup)
- [x] Compose file and `.env` on server (`.env` has 10 vars, mode 600, secrets generated on the server; compose config validates)
- [ ] GitHub secrets added
- Note: Claude can run server commands over SSH from the local shell (key is loaded in the Mac ssh-agent via `ssh-add --apple-use-keychain`). SSH from this shell occasionally times out; retry once. Never print `.env` values.
- [x] Hello-world: temporary Nginx on port 80 reachable from the internet at http://15.252.44.221 (test container removed afterwards; security group ports 80/443 verified)
- [x] Domain: `carbont.duckdns.org` (DuckDNS) points at `43.204.2.203`
- [x] HTTPS: Let's Encrypt certificate issued 2026-11-30 (expires 2027-02-28)
- [ ] Monthly certificate renewal cron job on the new server
- [ ] Smoke step in `deploy.yml` still deploys via SSM to the old instance id; update for the new server
- [x] Session notes folder `claude/` created, READMEs updated
- [x] PR `ops/aws-deployment` into `develop` opened (see GitHub; do not merge without the user's go-ahead)
- [x] Real app built and running on the new server; `deploy/smoke.sh https://carbont.duckdns.org` passed (2026-11-30)

### Activity log, seed data and AI (branch `feature/activity-log-seed-ai`)
- [x] Phase 0: log-style Activities page (filters, sorting, totals, detail view, CSV export, bulk delete) plus the matching API
- [x] Phase 1: V2 reference data (factors, incentive rules), deterministic demo seeder, AI forecast, anomalies and assistant, smoke test
- [x] Backend tests pass (205); frontend `tsc` and `npm run build` clean; `deploy/smoke.sh` passed against `localhost:5173`
- [x] Session notes: `claude/session-2026-11-28-activity-log-seed-ai.md`
- [x] Assistant rate limiter (20 questions per user per hour, HTTP 429) and `OpenAiCompatibleLlmClientTest` (fake provider); 211 backend tests pass
- [ ] Real LLM key not yet added on the server
- [x] Assistant tested locally against Groq (answered with `source: LLM`); not yet on the server
- [x] Phase 2: demo design: `docs/DEMO.md` (script, reset steps, talking points) and `docs/templates/demo-upload-2026-11.csv` (7 good rows, 1 bad row; checked locally, then the test rows were deleted)
- [ ] Phase 3: deployment (merge `develop` into `ops/aws-deployment`, GitHub secrets (see above), domain and HTTPS (see above), deploy, live smoke)
- [ ] Merge this branch and deploy
- [ ] Verify factor values against CEA and DESNZ editions
- [ ] Review the Activities page in a browser (not yet done by a person)
- [ ] Not done: URL-saved filters and a side drawer for record detail (detail is a modal today)
- [ ] The API accepts a `createdBy` filter, but the page has no control for it

## Decisions
- The Activities page change is additive only: existing behaviour, routes and the three original filters (facility, category, year) keep working.
- Demo data is deterministic: fixed random seed `20260101`, so every run produces the same records.
- Write or update the docs after every phase.
- AI assistant uses a free-tier OpenAI-compatible provider (Groq or Gemini), chat completions only.
- The LLM key lives only in `/opt/carbontrack/.env` on the server. Never in git, GitHub secrets or `VITE_` variables.
- Assistant rate limit: 20 questions per user per hour, in memory.
- Commit messages never mention Claude.
- No unnecessary code. Do not add features nobody asked for.

## Open items: AI key
- [ ] Create a provider key (Groq or Gemini) and check the model name on its page
- [ ] Test locally with the three LLM variables exported
- [ ] Add the key on the server (see `deploy/README.md`, "Add the AI key on the server")
- [ ] Set a usage cap in the provider console

## Standing rules
- Stop and report after each phase. Do not start the next phase without the user's go-ahead.
- Keep this file and the `claude/` session notes current.

## Values to fill in as we learn them (no secrets here)
- AWS region: ap-south-1 (Mumbai)
- Public IP (current server): 43.204.2.203 (no Elastic IP yet; it changes if the instance is stopped). Old t3.small Elastic IP: 15.252.44.221
- Instance: c7i-flex.large (3.7 GiB RAM). Old t3.small still exists; stop it when done.
- Domain: carbont.duckdns.org
- GitHub repo: sanehbir05-dot/CarbonTrack
