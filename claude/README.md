# claude/

Working notes from sessions with Claude Code on this project. They record decisions, what was done, problems and open items, so the next session starts with context.

| File | Contents |
|---|---|
| [session-2026-11-21-aws-setup.md](session-2026-11-21-aws-setup.md) | AWS account, EC2 server, Docker, SSH and the first reachability test |
| [session-2026-11-28-activity-log-seed-ai.md](session-2026-11-28-activity-log-seed-ai.md) | Log-style Activities page, reference data, demo seeder, AI endpoints, smoke test |
| [session-2026-11-29-ai-key-setup.md](session-2026-11-29-ai-key-setup.md) | Assistant rate limit, LLM client tests, steps to add the AI key on the server |
| [session-2026-11-30-new-server-deploy.md](session-2026-11-30-new-server-deploy.md) | Move to the c7i-flex server, build on the server, HTTPS, live smoke test |

Rules:
- One file per session, named `session-YYYY-MM-DD-<topic>.md`.
- No secrets, keys, passwords or `.env` values. Public details such as the Elastic IP are fine.
- Add the new file to the table above.
- Keep `CLAUDE.md` in the repo root current as well. It holds the standing instructions and the progress checklist.
