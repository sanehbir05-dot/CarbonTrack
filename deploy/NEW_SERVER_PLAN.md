# Plan: move the deployment to the c7i-flex.large server

Status: **done on 2026-11-30** (stack built, running, smoke test passed, browser login fixed with `CORS_ALLOWED_ORIGINS`, Groq key added, server now pulls `develop`). Still open: renewal cron job, section 5 clean-up. Differences from the plan below: branch `develop` (after PR #7), the clone is in `/opt/carbontrack/repo`, and `deploy/docker-compose.build.yml` is committed. The old t3.small server (`15.252.44.221`) only runs the Nginx hello-world test.

## Why
- The t3.small has 1.9 GB RAM, too little to build the backend (Maven) and web (Node) images on it.
- The c7i-flex.large has more RAM, is x86 (no emulation like building on an arm64 Mac), and already has Docker and Compose.
- Building on that server removes the need for GitHub secrets and GHCR for the first deploy. GitHub Actions can still be used later (`.github/workflows/deploy.yml` deploys through Session Manager; see `deploy/README.md` section 3).
- DNS: point DuckDNS (`carbont.duckdns.org`) at the new server's public IP.

## 1. What is needed before starting
- The new server's **public IP**.
- A **login that works from the Mac**, for example `ssh -i <key> ubuntu@<ip>`, so commands and their output can be run and read. (Session Manager also works but multi-line pastes break there.)
- A **go-ahead to clear out the old application** on it. Its containers and listeners are listed first and shown before anything is removed, because ports 80 and 443 must be free.

## 2. Steps on the new server (check each step before the next)
1. **Look around:** OS, Docker and Compose versions, RAM, disk, and what is listening on ports 80, 443 and 8080 (`docker ps -a`, `ss -ltnp`).
2. **Remove the old app's containers**, only after the list has been approved. Do not delete volumes or `/opt` data that might be wanted.
3. **Security group** (AWS console): ports 80 and 443 open to everyone, port 22 open to your own IP only.
4. **Prepare the host:** create `/opt/carbontrack`, add swap if there is none, and create a new `.env` with fresh secrets as in `deploy/README.md` section 2 (do not reuse the old server's values; leave the three `LLM_` lines blank until the Groq key is added by hand). Check it with `cut -d= -f1 .env` (names only).
5. **Get the code:** clone the repo, branch `ops/aws-deployment` (or `develop` once the deployment changes are merged).
6. **Build on the server:** add a small compose override (for example `deploy/docker-compose.build.yml`, about 10 lines, not written yet) so `docker compose build` builds the backend (`backend/`) and web (`frontend/Dockerfile`, context repo root) images from the clone. The prebuilt-image compose file (`docker-compose.prod.yml`) pulls from GHCR and cannot be used for this as it is.

## 3. DNS and certificate
1. **You** update DuckDNS so `carbont.duckdns.org` points at the new server's IP (this needs your DuckDNS login; the token stays with you). Confirm with `dig +short carbont.duckdns.org`.
2. Issue the certificate on the new server while port 80 is free (from `deploy/README.md` section 4), putting your own email in place of `YOUR_EMAIL`:
   ```bash
   docker run --rm -p 80:80 -v carbontrack_certbot-certs:/etc/letsencrypt certbot/certbot certonly --standalone -d carbont.duckdns.org --agree-tos -m YOUR_EMAIL --no-eff-email
   ```
   Check with `docker run --rm -v carbontrack_certbot-certs:/etc/letsencrypt certbot/certbot certificates`. The certificate must exist before the stack starts, because `deploy/nginx.conf` listens on 443.
   If it fails: connection refused or timeout means port 80 is not reachable (check the security group); a rate-limit error about `duckdns.org` means wait an hour and retry.
3. Set up the monthly renewal cron job from `deploy/README.md` section 4.

## 4. Build, start and check
1. Build the images on the server and start the stack. The first start creates the database and seeds the demo data (`APP_SEED_ENABLED=true`).
2. Run `bash deploy/smoke.sh https://carbont.duckdns.org`, then open the site in a browser and log in as `demo@carbontrack.in` / `Demo@1234`.
3. Add the Groq key by hand (`deploy/README.md`, "Add the AI key on the server"), then recreate the backend with `up -d backend`.

## 5. After it works
- Stop the old t3.small so you do not pay for both. Its Elastic IP `15.252.44.221` costs a little each hour while it is not attached to a running instance: release it, or keep it as a fallback.
- Update `CLAUDE.md` ("Values to fill in", "Deployment target") and the README with the new IP and instance type.
- Add a `claude/session-*.md` note.
- Never run `docker compose down -v` on the server, and never edit an applied Flyway migration.

## Notes and trade-offs
- Builds compete with the running app for CPU and RAM. That can slow the site for a few minutes during a build, which is fine for a demo.
- A c7i-flex costs more per hour than a t3.small. Check whether free-tier credit covers it.
- Automatic deploys later still work once a repo admin adds the secrets listed in `deploy/README.md` section 3.
