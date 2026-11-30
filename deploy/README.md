# Deploying CarbonTrack on AWS

Target: one EC2 instance, Docker Compose (`db`, `backend`, `web`).

**Status (see `CLAUDE.md` and `claude/` for details):** the app is live at https://carbont.duckdns.org on a **c7i-flex.large** (3.7 GiB RAM, Ubuntu 26.04, Elastic IP `43.204.2.203`). It is **built on the server** from a clone of the repo (see "Update the server" below), HTTPS works (Let's Encrypt), and the AI assistant runs on Groq. The sections below were first written for the original t3.small (`15.252.44.221`, prebuilt GHCR images); where they differ from the current server, "Current server" below wins. Still open: certificate renewal cron job on the new server, GitHub secrets and a `deploy.yml` that fits build-on-server, stopping the old t3.small.

## Current server (c7i-flex, build on the server)
- Folder `/opt/carbontrack`: the real `.env` (never in git, mode 600) and `repo/` (a clone of this repo on branch `develop`). The old `docker-compose.prod.yml` copy there is no longer used.
- Session Manager only (no SSH). The shell is plain `sh` as `ssm-user`: use `sudo docker ...`, run `bash` first for `read -s`, never rely on `$USER` (it is `root`), and give multi-line commands as one line. Do not end a `&&` chain with `&` (the whole chain is suspended): background only the final build command.
- The server also holds a stopped ClassSight stack (another project). Do not delete its containers, images or volumes.
- `.env` needs `CORS_ALLOWED_ORIGINS=https://carbont.duckdns.org`. The backend does not read `X-Forwarded-Proto`, so without it browser logins return 403 (`smoke.sh` does not catch this: curl sends no `Origin`).

### Update the server
```bash
cd /opt/carbontrack/repo && git pull
nohup sudo docker compose -p carbontrack --env-file /opt/carbontrack/.env -f deploy/docker-compose.prod.yml -f deploy/docker-compose.build.yml up -d --build > /opt/carbontrack/build.log 2>&1 &
```
Check with `tail -n 12 /opt/carbontrack/build.log` (done at `Container carbontrack-web-1 Started`), then `bash deploy/smoke.sh https://carbont.duckdns.org` from your machine. Use `-p carbontrack`: the certificate volume is `carbontrack_certbot-certs`.

### Renew the certificate (monthly)
One line, run once in Session Manager (`sudo crontab -l` to check):
```bash
(sudo crontab -l 2>/dev/null; echo '0 4 1 * * cd /opt/carbontrack/repo && C="docker compose -p carbontrack --env-file /opt/carbontrack/.env -f deploy/docker-compose.prod.yml -f deploy/docker-compose.build.yml"; $C stop web; docker run --rm -p 80:80 -v carbontrack_certbot-certs:/etc/letsencrypt certbot/certbot renew >/dev/null 2>&1; $C start web') | sudo crontab -
```

## 1. AWS account
- Turn on MFA for root and use an IAM admin user.
- Create a Budget (about $25/month) with email alerts.
- Use one region. This project uses `ap-south-1` (Mumbai).

## 2. EC2 host
1. Create an IAM role `carbontrack-ec2-ssm` (trusted entity EC2, policy `AmazonSSMManagedInstanceCore`). It lets you open a browser terminal through Session Manager.
2. Launch Ubuntu 24.04, t3.small, 25 GB gp3. Attach the role under Advanced details, and proceed without a key pair.
3. Security group: 80 and 443 from anywhere. Never open 5432 or 8080. Add 22 from **My IP** only after step 5 below.
4. Allocate an Elastic IP and attach it.
5. Connect with **Connect > Session Manager** (you are `ssm-user`). To also use SSH, create a key on your own machine and install its public key:
   ```bash
   ssh-keygen -t ed25519 -f ~/.ssh/carbontrack_ed25519 -C carbontrack-ec2
   ```
   Then run this once in Session Manager, with your public key pasted in:
   ```bash
   sudo mkdir -p /home/ubuntu/.ssh && echo '<PUBLIC_KEY>' | sudo tee -a /home/ubuntu/.ssh/authorized_keys >/dev/null && sudo chown -R ubuntu:ubuntu /home/ubuntu/.ssh && sudo chmod 700 /home/ubuntu/.ssh && sudo chmod 600 /home/ubuntu/.ssh/authorized_keys
   ```
   Connect with `ssh -i ~/.ssh/carbontrack_ed25519 ubuntu@<elastic-ip>`. If SSH times out, your IP changed: update the port 22 rule.
6. Install Docker and add swap. **In Session Manager, paste one command per line.** Multi-line pastes get joined and break commands. Over SSH this does not matter.
   ```bash
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker ubuntu
   sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```
7. Set up the app folder and files:
   ```bash
   sudo mkdir -p /opt/carbontrack && sudo chown ubuntu /opt/carbontrack
   scp -i ~/.ssh/carbontrack_ed25519 deploy/docker-compose.prod.yml ubuntu@<elastic-ip>:/opt/carbontrack/
   ```
   Create the real `.env` on the server with generated secrets (it never leaves the server):
   ```bash
   printf 'GHCR_OWNER=<github-owner-lowercase>\nDB_USERNAME=carbontrack\nDB_PASSWORD=%s\nJWT_SECRET=%s\nJWT_EXPIRY_MINUTES=1440\nAPP_SEED_ENABLED=true\nJAVA_TOOL_OPTIONS=-Xmx512m\nCORS_ALLOWED_ORIGINS=https://carbont.duckdns.org\nLLM_BASE_URL=\nLLM_API_KEY=\nLLM_MODEL=\n' "$(openssl rand -hex 16)" "$(openssl rand -hex 48)" > /opt/carbontrack/.env && chmod 600 /opt/carbontrack/.env
   ```
   Check it (prints names only): `cd /opt/carbontrack && cut -d= -f1 .env && docker compose -f docker-compose.prod.yml config --quiet && echo OK`
8. Check the server is reachable: run `docker run -d --rm --name hello-web -p 80:80 nginx:1.27-alpine`, open `http://<elastic-ip>`, then `docker stop hello-web`.
9. Make the two GHCR packages public, or run `docker login ghcr.io` with a read-only token.

## 3. GitHub secrets
The deploy workflow connects to the server through AWS Systems Manager (Session Manager), not SSH, so port 22 can stay closed to GitHub. Add these repository secrets (Settings > Secrets and variables > Actions):

| Secret | Value |
|---|---|
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | Access key of a dedicated IAM user for deploys (see below) |
| `EC2_INSTANCE_ID` | The instance id, `i-...`, from the EC2 console |
| `EC2_HOST` | `carbont.duckdns.org`, used only by the final smoke test (`https://$EC2_HOST`) |

The region (`ap-south-1`) is set in `.github/workflows/deploy.yml`.

**IAM user for deploys.** In IAM create a user such as `carbontrack-github-deploy` with no console access, create an access key for it, and attach this inline policy (replace the region, account id and instance id):
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {"Effect": "Allow", "Action": "ssm:SendCommand",
     "Resource": ["arn:aws:ssm:ap-south-1::document/AWS-RunShellScript",
                  "arn:aws:ec2:ap-south-1:<account-id>:instance/<instance-id>"]},
    {"Effect": "Allow", "Action": ["ssm:GetCommandInvocation", "ssm:ListCommandInvocations"], "Resource": "*"}
  ]
}
```
The instance already has the role `carbontrack-ec2-ssm`, so the SSM agent accepts the command. Commands run as root in `/opt/carbontrack`. `EC2_USER` and `EC2_SSH_KEY` are no longer used.

## 4. Domain and HTTPS
Domain: `carbont.duckdns.org` (DuckDNS, free). Its record points at the Elastic IP `43.204.2.203` (the current server; the old t3.small was `15.252.44.221`); check with `dig +short carbont.duckdns.org`. `nginx.conf` is written for this name. To use another name, replace it in `nginx.conf` (4 places) and below.

`nginx.conf` listens on 443 with a certificate, so **the certificate must exist before the first deploy**, or the `web` container will not start. Issue it once, on the server, while port 80 is still free (nothing running on it):
```bash
cd /opt/carbontrack
docker run --rm -p 80:80 -v carbontrack_certbot-certs:/etc/letsencrypt certbot/certbot certonly --standalone -d carbont.duckdns.org --agree-tos -m <your-email> --no-eff-email
```
Use the real volume name from `docker volume ls` if it is not `carbontrack_certbot-certs` (the prefix is the compose project, the folder name). The certificate lasts 90 days. Renewal uses port 80, so stop `web` first. Add this monthly cron job (certbot only renews when the certificate is within 30 days of expiry, so most runs just stop and start `web` for a few seconds):
```bash
0 4 1 * * cd /opt/carbontrack && docker compose -f docker-compose.prod.yml stop web; docker run --rm -p 80:80 -v carbontrack_certbot-certs:/etc/letsencrypt certbot/certbot renew >/dev/null 2>&1; docker compose -f docker-compose.prod.yml start web
```
Check it works once by hand with `certbot/certbot renew --dry-run` in the same `docker run` form.

Set the GitHub secret `EC2_HOST` to `carbont.duckdns.org`. The deploy workflow uses it for the final smoke test (`https://$EC2_HOST`). After deploying, run `bash deploy/smoke.sh https://carbont.duckdns.org`.

Note: Let's Encrypt limits how many certificates can be issued per week for a shared parent domain such as `duckdns.org`. If issuing fails with a rate-limit message, wait and retry.

## Add the AI key on the server
The assistant works without a key (rule-based answers). To use an LLM, add a provider key. Rules: the key lives only in `/opt/carbontrack/.env` (mode 600). Never put it in git, in GitHub secrets, in a `VITE_` variable, in chat or in a command you paste into a shared terminal log.

1. Create a key in the provider's console (see the README "AI features" section for base URLs) and check the model name on the provider's page. Set a usage cap there if the provider offers one.
2. Connect: on the current server open Session Manager (type `bash` first); on the old one `ssh -i ~/.ssh/carbontrack_ed25519 ubuntu@<elastic-ip>`. Then `cd /opt/carbontrack`.
3. Edit the three lines without printing them. In Session Manager: `read -rsp "Groq key: " K && echo && read -rp "Model name: " M && sed -i -e "s|^LLM_BASE_URL=.*|LLM_BASE_URL=https://api.groq.com/openai/v1|" -e "s|^LLM_API_KEY=.*|LLM_API_KEY=$K|" -e "s|^LLM_MODEL=.*|LLM_MODEL=$M|" .env && unset K M`. Or by hand with `nano .env`. Fill `LLM_BASE_URL=` (no `/chat/completions`), `LLM_API_KEY=` and `LLM_MODEL=`, with no quotes and no spaces. Save with Ctrl+O, Enter, Ctrl+X.
4. Check the file without showing values: `cut -d= -f1 .env` (names only) and `stat -c %a .env` (should print 600). If it is not 600, run `chmod 600 .env`.
5. Apply it: `sudo docker compose -p carbontrack --env-file /opt/carbontrack/.env -f repo/deploy/docker-compose.prod.yml -f repo/deploy/docker-compose.build.yml up -d backend` (on the old server: `docker compose -f docker-compose.prod.yml up -d backend`). This recreates the backend with the new environment. `docker compose restart` does **not** re-read `.env`. Never run `docker compose down -v`.
6. Verify: open the AI Insights page, ask a question, and look for the tag "Answered by LLM". Then run `docker compose -f docker-compose.prod.yml logs --tail=50 backend`. A line starting "LLM call failed, using the rule-based answer" means the key, model name or base URL is wrong (the line shows the HTTP status, never the key). The page then shows "Rule-based answer".
7. Remove the key (back to rule-based answers): empty the three lines in `.env` (or delete the key value and keep the names), then run the command in step 5 again. Revoke the key in the provider's console if it may have leaked.

Each user can ask 20 questions per hour (HTTP 429 after that), which protects the free quota.

## 5. Operations
- Never run `docker compose down -v` on the server (it deletes the database).
- Never edit a Flyway migration that has already run. Add a new one.
- Check `docker stats` and `df -h` now and then. Back up with `pg_dump` to a private S3 bucket.
- Smoke test: `bash deploy/smoke.sh https://<domain>`.
