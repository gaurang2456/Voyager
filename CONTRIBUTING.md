# Contributing to Voyager

First of all, thank you for your interest in contributing to Voyager! 🌍

Voyager is an AI-powered, map-first travel planning platform built with React 19, TypeScript, Spring Boot (Java 21) and PostgreSQL.

We welcome bug fixes, feature improvements, security enhancements, tests, documentation updates and other meaningful contributions.

This guide explains how to set up, develop, test and submit contributions to the project.

## 1. Before You Start

Before working on a contribution:

1. Check existing issues and pull requests to see whether the bug or feature has already been reported or discussed.
2. For new features, open an issue using the feature request template describing your idea and proposed approach.
3. Wait for maintainer approval before starting work on substantial changes.
4. For existing issues, wait until the maintainer has discussed or assigned the task to you.

Please avoid starting work on an issue that is already assigned to someone else.

**Note:** Opening an issue or expressing interest does not automatically mean a contribution has been approved.

## 2. Getting Started

### Prerequisites

Make sure you have the following installed:

- Git
- Java 21 (JDK 21)
- Maven Wrapper (`./mvnw` on Linux/macOS/WSL or `.\mvnw.cmd` on Windows — no separate Maven install required)
- Node.js (v22 LTS recommended) and npm
- PostgreSQL 17 (local install or via Docker Compose)
- Docker and Docker Compose (optional, recommended for local PostgreSQL + backend setup)

### Fork, Clone & Upstream Remote

1. Fork [gaurang2456/Voyager](https://github.com/gaurang2456/Voyager) on GitHub.
2. Clone your fork:

```bash
git clone https://github.com/YOUR_USERNAME/Voyager.git
cd Voyager
```

3. Add the upstream repository remote so you can stay synced with `main`:

```bash
git remote add upstream https://github.com/gaurang2456/Voyager.git
git fetch upstream
```

## 3. Setting Up the Project

Voyager consists of two applications under `Backend/` and `Frontend/`. Copy `.env.example` to `.env` for Docker Compose or configure equivalent environment variables locally.

### Environment Variables

**Docker Compose PostgreSQL:**

```env
POSTGRES_DB=voyager
POSTGRES_USER=postgres
POSTGRES_PASSWORD=
```

**Backend (`Backend/src/main/resources/application.properties`):**

```env
DB_URL=jdbc:postgresql://localhost:5432/voyager
DB_USERNAME=
DB_PASSWORD=
JWT_SECRET=
JWT_EXPIRATION=3600000
GEMINI_API_KEY=
WEATHER_API_KEY=
GOOGLE_PLACES_API_KEY=
PHOTO_STORAGE_DIR=./data/trip-photos
SPRING_PROFILES_ACTIVE=dev
```

- `JWT_SECRET` is required and must be at least 32 characters for HS256 token signing.
- `PHOTO_STORAGE_DIR` defaults to `./data/trip-photos` when running on the host (use `/app/data/trip-photos` inside Docker Compose).
- `SPRING_PROFILES_ACTIVE=dev` enables `spring.jpa.show-sql=true` and `DEBUG` Spring Security logs (`application-dev.properties`). Base `application.properties` and `prod` disable SQL logging and Security `TRACE` logs by default.

**Frontend (`Frontend/`):**

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_API_URL= # Optional fallback alias if VITE_API_BASE_URL is not set
VITE_CARTO_API_KEY= # Optional; falls back to OpenStreetMap tiles when omitted
```

### Option A: Local Database + Backend + Frontend

1. Create a local PostgreSQL database (for example, `voyager`) and set the backend environment variables above.
2. Start the backend from `Backend/` using the Maven Wrapper:

Linux/macOS/WSL:

```bash
cd Backend
./mvnw spring-boot:run
```

Windows (PowerShell):

```powershell
cd Backend
.\mvnw.cmd spring-boot:run
```

3. Start the frontend from `Frontend/` in another terminal:

```bash
cd Frontend
npm ci
npm run dev
```

### Option B: Docker Compose (PostgreSQL + Backend)

From the repository root:

```bash
cp .env.example .env
# Fill in local POSTGRES_PASSWORD, DB_USERNAME, DB_PASSWORD, JWT_SECRET, and API keys
docker compose up --build
```

Docker Compose preserves PostgreSQL data in `postgres-data` and uploaded trip photos in `trip-photos-data` (`/app/data/trip-photos`). Run `Frontend/` separately with `npm ci` and `npm run dev`.

## 4. Database & Flyway Migration Guidelines

Voyager manages PostgreSQL schema changes with **Flyway** (`Backend/src/main/resources/db/migration/`) and enforces `spring.jpa.hibernate.ddl-auto=validate`:

- Name new migrations sequentially: `V<version>__<short_description>.sql` (for example, `V3__add_trip_notes_index.sql`).
- **Never edit or delete** an existing migration file after it has been merged, because Flyway verifies file checksums in `flyway_schema_history`.
- Avoid destructive schema changes (`DROP TABLE`, `DROP COLUMN`) without a clear, backwards-compatible migration path for existing records.
- Do not enable `spring.flyway.baseline-on-migrate=true` permanently or rely on Hibernate `ddl-auto=update`.
- Test migrations cleanly against PostgreSQL or H2 with `ddl-auto=validate` enabled.

## 5. Creating a Branch

Keep `main` synced with upstream, and create a new branch for every contribution:

```bash
git checkout main
git pull upstream main
git checkout -b <prefix>/<short-description>
```

Recommended branch prefixes:

- `feat/` — New features
- `fix/` — Bug fixes
- `docs/` — Documentation changes
- `refactor/` — Code restructuring
- `test/` — Test additions or improvements
- `chore/` — Maintenance, CI or tooling changes

Examples:

```bash
git checkout -b fix/invalid-trip-date
git checkout -b feat/pdf-itinerary-export
git checkout -b docs/update-installation-guide
```

Never commit directly to `main` or force-push shared branches.

## 6. Coding Guidelines

- Follow existing project structure and naming conventions.
- Keep changes focused on a single issue; avoid unrelated refactoring.
- Avoid introducing unnecessary dependencies.
- Handle errors, null/empty states and edge cases properly.
- Do not introduce breaking API changes without discussing them first.

### Frontend (React 19 / TypeScript)

- Write functional components and hooks with strict TypeScript types.
- Follow existing Zustand store, TanStack Query and Axios service patterns.
- Reuse shared UI components and Tailwind CSS styling conventions.
- Handle loading, empty and error states cleanly and keep views responsive.

### Backend (Spring Boot / Java 21)

- Keep controllers, services, repositories, entities and DTOs cleanly separated.
- Place business logic in `@Service` classes rather than controllers.
- Validate request payloads with Jakarta Bean Validation (`@Valid`) and service-level checks.
- Return appropriate HTTP status codes and sanitize error messages in `GlobalExceptionHandler` so internal details are never leaked.
- Preserve JWT authentication and per-user resource ownership checks on all user-scoped endpoints.

## 7. Security & Secret-Handling Requirements

- **Never commit** `.env` files, API keys (`GEMINI_API_KEY`, `WEATHER_API_KEY`, `GOOGLE_PLACES_API_KEY`), database credentials, `JWT_SECRET` values, certificates or uploaded local media (`data/`).
- Keep all external API calls and secrets on the backend—never expose private keys in `Frontend/`.
- Treat AI-generated output and user inputs (URLs, uploaded files, query parameters) as untrusted and validate them strictly.
- **Do not report security vulnerabilities in public issues or pull requests.** Follow [SECURITY.md](SECURITY.md) to report vulnerabilities privately.

## 8. Testing & Build Commands

Run all relevant checks before opening a pull request, and report exact commands and results honestly. Do not claim checks passed if they were skipped or failed.

### Backend (from `Backend/`)

Run the test suite (requires `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and API key env vars — H2 in-memory `jdbc:h2:mem:voyager_test;DB_CLOSE_DELAY=-1` or local PostgreSQL can be used):

```bash
./mvnw test
```

On Windows (PowerShell):

```powershell
.\mvnw.cmd test
```

Build the backend JAR:

```bash
./mvnw clean package -DskipTests
```

### Frontend (from `Frontend/`)

```bash
npm ci
npm run lint
npm run build
```

*(Note: `Frontend/package.json` currently defines `lint` and `build`, with no dedicated frontend test script yet.)*

### Docker Compose

Validate configuration syntax against `.env.example`:

```bash
docker compose --env-file .env.example config
```

## 9. Commit & Pull Request Submission

### Commit Messages

Use clear, concise conventional commit messages:

- `feat:` New functionality
- `fix:` Bug fixes
- `docs:` Documentation changes
- `refactor:` Code restructuring
- `test:` Test-related changes
- `chore:` Maintenance or CI tasks

Examples:

```bash
git commit -m "feat: add PDF itinerary export"
git commit -m "fix: handle invalid trip dates"
git commit -m "docs: improve setup instructions"
```

### Submitting a Pull Request

1. Push your branch to your fork:

```bash
git push -u origin your-branch-name
```

2. Open a pull request targeting `gaurang2456/Voyager:main`.
3. Fill out all sections of `.github/PULL_REQUEST_TEMPLATE.md`:
   - Clear title and concise summary
   - Linked issue (`Closes #...`)
   - Implementation details and migration notes (if applicable)
   - Exact tests/commands executed and results
   - Screenshots for UI changes
   - Confirmation that no secrets, `.env` files or build artifacts are included

## 10. Code Review & Maintainer Approval

Every pull request goes through maintainer review:

- Automated CI checks (`Frontend` and `Backend`) and manual code reviews evaluate correctness, security and maintainability.
- Reviewers may request changes, additional tests or documentation updates.
- Address feedback cleanly with follow-up commits on your branch.
- **Only the repository maintainer or authorised collaborators can approve and merge pull requests.**

## 11. Reporting Bugs & Requesting Features

- **Bugs**: Use the [Bug Report template](.github/ISSUE_TEMPLATE/bug_report.yml) and include clear reproduction steps, expected vs actual behaviour, environment details and relevant logs/screenshots (with any secrets redacted).
- **Feature requests**: Use the [Feature Request template](.github/ISSUE_TEMPLATE/feature_request.yml) and explain the problem, proposed solution and user benefit before implementing large changes.

## 12. Community Guidelines

Be respectful, welcoming and constructive in all issues, pull requests and discussions. All contributors are expected to uphold our [Code of Conduct](CODE_OF_CONDUCT.md).

---

Thank you for helping make Voyager better! **Happy contributing! 🌍**
