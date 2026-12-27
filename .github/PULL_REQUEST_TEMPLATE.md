## Summary of Changes

<!-- Keep pull requests focused on a single issue or improvement. Summarize what changed and why. -->

## Related Issue

<!-- Link the issue this PR addresses (for example: Closes #123). -->
Closes #

## Type of Change

- [ ] Bug fix (non-breaking change addressing an issue)
- [ ] New feature (non-breaking change adding functionality)
- [ ] Security or authorization hardening
- [ ] Database migration / configuration update
- [ ] Documentation update
- [ ] Refactoring / chore / CI

## Implementation Details

<!-- Briefly explain key backend, frontend, API contract, or database migration details. -->

## Testing Performed

<!-- List the exact commands you ran and observed results. Do not claim checks passed if they were not run. -->

- **Backend** (`./mvnw test`, `./mvnw clean package -DskipTests`):
- **Frontend** (`npm run lint`, `npm run build`):
- **Docker Compose** (`docker compose --env-file .env.example config`, if applicable):
- **Manual verification**:

## Screenshots (for UI changes)

<!-- Attach before/after screenshots or screen recordings for frontend changes. Remove this section if not applicable. -->

## Checklist

- [ ] Changes are focused on the linked issue without unrelated edits
- [ ] Followed Voyager's coding conventions (`CONTRIBUTING.md`)
- [ ] Updated documentation / `README.md` / `.env.example` where needed
- [ ] Added or updated Flyway migrations cleanly without modifying previously merged migrations (if DB schema changed)
- [ ] Confirmed no `.env` files, API keys, passwords, JWT secrets, uploaded media, or build artifacts (`dist/`, `target/`) are committed
