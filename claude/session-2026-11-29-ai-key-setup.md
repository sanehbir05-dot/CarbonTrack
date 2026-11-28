# Session notes: AI key setup preparation (29 Nov 2026)

Branch: `feature/activity-log-seed-ai` (not merged). Owner: Manit. No secrets are stored here.

## Goal
Make the assistant safe to switch on with a free-tier LLM key: limit usage per user, test the client without a real provider, and document how to add the key on the server.

## Decisions

| Decision | Choice | Why |
|---|---|---|
| Provider | Free-tier OpenAI-compatible (Groq or Gemini), chat completions only | No cost, one client for both. |
| Key location | Only `/opt/carbontrack/.env` on the server | Never in git, GitHub secrets or `VITE_` variables. |
| Rate limit | 20 questions per user per hour, in memory | A public demo must not use up the free quota. Resets on restart. |

## What was added
- `AssistantRateLimiter` (sliding one-hour window per user), `TooManyRequestsException` and a 429 handler in `GlobalExceptionHandler`.
- `OpenAiCompatibleLlmClientTest`, which runs the client against a fake provider built on the JDK `HttpServer`.
- Docs: README "AI features" (how each feature works, what is sent, limits, provider examples), `deploy/README.md` section "Add the AI key on the server", `CLAUDE.md` progress, decisions and open items.

## Verification done
- 211 backend tests pass.
- Live check against the running backend: 20 assistant requests returned 200, the 21st returned 429.

## What was NOT done
- No call to a real provider yet. The client has only run against the fake server.
- Nothing is on the server: `LLM_*` in `/opt/carbontrack/.env` are still blank.

## Next steps
- [ ] Create a provider key and check the model name on the provider's page.
- [ ] Test locally with `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL` exported; confirm the page shows "Answered by LLM".
- [ ] Add the key on the server following `deploy/README.md`, then verify through the AI Insights page and the backend logs.
- [ ] Set a usage cap in the provider console.

## Rules to keep
- Never commit or paste the key. Never run `docker compose down -v`.
