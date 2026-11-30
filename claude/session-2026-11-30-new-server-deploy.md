# Session notes: deploy to the c7i-flex server (30 Nov 2026)

Branch: `ops/aws-deployment`. Owner: Manit. No secrets are stored here.

## Result
CarbonTrack runs at https://carbont.duckdns.org (server `43.204.2.203`). `deploy/smoke.sh https://carbont.duckdns.org` passed.

## What was done
- Looked at the server read-only: Ubuntu 26.04, x86_64, 3.7 GiB RAM, 2 GB swap already present, Docker 29.9 and Compose v5.6.
- The server was running another project, ClassSight (Caddy, frontend, backend, Postgres). With Manit's go-ahead its four containers were **stopped, not removed**; images and volumes are kept. Ports 80 and 443 were then free.
- Created `/opt/carbontrack`, cloned the repo (branch `ops/aws-deployment`) to `/opt/carbontrack/repo`, wrote `deploy/docker-compose.build.yml` and a fresh `.env` (10 variables, mode 600, LLM lines blank).
- DuckDNS pointed at the new IP; Let's Encrypt certificate issued with certbot standalone (volume `carbontrack_certbot-certs`, expires 2027-02-28).
- Built the images on the server and started the stack with the two compose files.

## Problems and fixes
- In Session Manager `$USER` is `root` although the login is `ssm-user`. `chown $USER` gave the folder to root. Fixed with `chown ssm-user`.
- A `cd ... && ... || echo` chain printed "ports free" although the `cd` had failed. Do not use `||` echo as a success check.
- `docker` needs `sudo` for `ssm-user`.

## Not done
- [ ] Monthly certificate renewal cron job (paths differ from `deploy/README.md`: use the two-file compose command from `CLAUDE.md`).
- [ ] Add the Groq key (`deploy/README.md`, "Add the AI key on the server").
- [ ] `deploy.yml` and the GitHub secrets still assume the old instance and prebuilt GHCR images.
- [ ] Stop the old t3.small, release or keep its Elastic IP. Consider an Elastic IP for the new server (the public IP changes if it is stopped, and DuckDNS would need updating).
- [ ] Commit `deploy/docker-compose.build.yml` and these notes (nothing committed this session).

## Rules to keep
- Never run `docker compose down -v`. Do not delete ClassSight's volumes.
