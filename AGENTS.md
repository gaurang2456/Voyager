# AGENTS.md

# Voyager - AI Agent Instructions

## 1. Project Overview

Voyager is an AI-powered, map-first travel planning platform built with React 19, TypeScript and Spring Boot.

It allows users to generate personalised travel itineraries, visualise activities on interactive maps, explore routes, check weather information and modify trips using natural language.

When working on this repository, preserve the existing architecture, conventions and functionality.

## 2. Project Structure

```text
Voyager/
├── Backend/
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   ├── .mvn/
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   └── Dockerfile
│
├── Frontend/
│   ├── src/
│   │   ├── api/
│   │   ├── assets/
│   │   ├── components/
│   │   ├── hooks/
│   │   ├── lib/
│   │   ├── services/
│   │   ├── store/
│   │   ├── types/
│   │   └── utils/
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.ts
│
├── docker-compose.yml
├── README.md
├── CONTRIBUTING.md
├── CODE_OF_CONDUCT.md
└── AGENTS.md
```

Always inspect the relevant source directories before making changes. The structure above describes the main repository layout, not every file.

## 3. Technology Stack

### Frontend
- React 19
- TypeScript
- Vite
- Zustand
- TanStack Query
- Axios
- Tailwind CSS

### Backend
- Java 21
- Spring Boot 4.1.0
- Spring Security
- JWT
- Spring Data JPA
- PostgreSQL
- Maven

### External Services
- Google Gemini API
- Google Maps API
- OpenWeather API

Use existing dependencies and conventions. Do not introduce alternative frameworks without a clear technical reason.

## 4. General Development Rules

Before making changes:

1. Inspect the relevant files.
2. Understand the existing implementation.
3. Check related components, services and API contracts.
4. Identify potential regressions.
5. Make the smallest reasonable change that solves the task.

Always:
- Follow existing naming conventions.
- Write readable, maintainable code.
- Reuse existing components and utilities.
- Handle loading, empty and error states.
- Validate user input.
- Avoid unnecessary dependencies.
- Keep changes focused on the assigned issue.

Never:
- Rewrite unrelated parts of the application.
- Remove existing functionality without approval.
- Hardcode API keys or credentials.
- Commit secrets or environment files containing real credentials.
- Claim tests passed without running them.
- Commit generated build artefacts unless required.

## 5. Frontend Guidelines

All frontend work belongs inside `Frontend/`.

- Use functional React components and hooks.
- Use TypeScript types and interfaces appropriately.
- Follow existing Zustand store patterns.
- Use TanStack Query for server-state management where appropriate.
- Follow existing Axios API service patterns.
- Maintain responsive layouts.
- Handle loading and error states.
- Reuse existing UI components.
- Avoid duplicating business logic.

Do not introduce another state-management or data-fetching library without approval.

### Frontend Commands

Run commands from the `Frontend/` directory.

Install dependencies:

```bash
npm ci
```

Start development server:

```bash
npm run dev
```

Build the application:

```bash
npm run build
```

Run linting:

```bash
npm run lint
```

Preview production build:

```bash
npm run preview
```

The current `package.json` does not define a dedicated test script. Do not invent or assume one exists.

## 6. Backend Guidelines

All backend work belongs inside `Backend/`.

Follow the existing Spring Boot architecture.

- Keep controllers, services, repositories and DTOs appropriately separated.
- Keep business logic in service classes.
- Validate incoming requests.
- Handle exceptions consistently.
- Use appropriate HTTP status codes.
- Preserve authentication and authorisation rules.
- Avoid exposing sensitive information.
- Follow existing entity and repository conventions.

Do not bypass security configurations or introduce insecure authentication shortcuts.

### Backend Commands

Run commands from the `Backend/` directory.

Run the application:

Linux/macOS/WSL:

```bash
./mvnw spring-boot:run
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Run tests:

Linux/macOS/WSL:

```bash
./mvnw test
```

Windows:

```powershell
.\mvnw.cmd test
```

Build the project:

```bash
./mvnw clean package
```

On Windows, use `.\mvnw.cmd` instead.

Use the Maven Wrapper rather than requiring contributors to install a separate Maven version.

## 7. API and Database Changes

Before modifying APIs:

- Inspect existing endpoint contracts.
- Check frontend dependencies on request and response structures.
- Preserve compatibility wherever possible.
- Update related frontend integrations when necessary.

Before modifying database entities or schemas:

- Inspect existing relationships and constraints.
- Consider the effect on existing records.
- Avoid destructive schema changes.
- Maintain compatibility with existing data.

## 8. AI and External API Integration

When working with Gemini, Google Maps or OpenWeather:

- Reuse existing integration services.
- Keep credentials in environment variables.
- Handle API failures and timeouts.
- Validate external API responses.
- Never expose secret API credentials to the frontend.
- Treat AI-generated itinerary data as untrusted until validated.
- Validate generated data before persisting or displaying it.

## 9. Docker Guidelines

The repository includes:

- Root `docker-compose.yml`
- `Backend/Dockerfile`

Before modifying Docker configuration:

- Understand the existing service dependencies.
- Preserve database health checks.
- Avoid exposing unnecessary ports.
- Do not commit real credentials.
- Never introduce production secrets into Docker configuration.
- Test changes using the existing Docker workflow when possible.

Do not modify unrelated Docker configuration while working on application features.

## 10. Testing and Verification

Before completing a task:

### Frontend
Run:

```bash
npm run lint
npm run build
```

### Backend
Run:

```bash
./mvnw test
```

Also verify affected functionality manually when practical.

If a check cannot be executed, clearly explain why.

Do not modify unrelated tests just to make a build pass.

## 11. Git and Pull Request Rules

- Work on the assigned feature or bug-fix branch.
- Never commit directly to `main`.
- Keep commits focused and descriptive.
- Do not force-push shared branches.
- Do not merge pull requests.
- Do not modify branch protection settings.
- Do not approve or close pull requests unless explicitly authorised.

Only the project maintainer decides whether a contribution is accepted and merged.

## 12. Scope and Issue Requirements

- Work only on the assigned issue or task.
- Do not independently expand the scope.
- Ask for clarification when requirements are unclear.
- Discuss significant architectural changes before implementation.
- Avoid duplicate implementations.
- Do not start substantial unapproved feature work.

## 13. Final Response Requirements

After completing a task, provide:

1. Summary of changes.
2. Files modified.
3. Important implementation decisions.
4. Tests and checks performed.
5. Known limitations or remaining work.

Be honest about what was tested and what remains unverified.

---

**Primary principle:** Understand Voyager before changing Voyager. Preserve existing functionality, keep changes focused, and prioritise correctness, security and maintainability.
