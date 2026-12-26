# Contributing to Voyager

First of all, thank you for your interest in contributing to Voyager! 🌍

Voyager is an AI-powered, map-first travel planning platform built with React, TypeScript, Spring Boot and PostgreSQL.

We welcome bug fixes, feature improvements, documentation updates and other meaningful contributions.

This guide explains how to contribute to the project.

## 1. Before You Start

Before working on a contribution:

1. Check the existing issues to see whether the problem or feature has already been discussed.
2. For new features, open an issue describing your idea and proposed approach.
3. Wait for maintainer approval before starting work on substantial changes.
4. For existing issues, wait until the maintainer has discussed or assigned the task to you.

Please avoid starting work on an issue that is already assigned to someone else.

**Note:** Opening an issue or expressing interest does not automatically mean the contribution has been approved.

## 2. Getting Started

### Prerequisites

Make sure you have the following installed:

- Git
- Node.js and npm
- Java (compatible with the backend configuration)
- Maven (or use the included Maven Wrapper)
- PostgreSQL

### Fork the Repository

1. Fork the repository on GitHub.
2. Clone your fork:

```bash
git clone https://github.com/YOUR_USERNAME/Voyager.git
cd Voyager
```

3. Add the original repository as an upstream remote:

```bash
git remote add upstream https://github.com/gaurang2456/Voyager.git
```

## 3. Setting Up the Project

Voyager consists of two main applications: Frontend and Backend.

### Backend Setup

Navigate to the backend directory:

```bash
cd Backend
```

Configure the required environment variables and database credentials.

The backend requires:

```env
DATABASE_URL=
DATABASE_USERNAME=
DATABASE_PASSWORD=
JWT_SECRET=
GEMINI_API_KEY=
GOOGLE_MAPS_API_KEY=
WEATHER_API_KEY=
```

Start the backend:

```bash
./mvnw spring-boot:run
```

On Windows, use:

```bash
mvnw.cmd spring-boot:run
```

### Frontend Setup

Open another terminal:

```bash
cd Frontend
```

Install dependencies:

```bash
npm install
```

Configure the frontend environment:

```env
VITE_API_URL=
```

Start the development server:

```bash
npm run dev
```

Never commit API keys, passwords, database credentials or other secrets.

## 4. Creating a Branch

Create a separate branch for every contribution.

Keep branch names descriptive:

```bash
git checkout -b fix/issue-description
```

Examples:

```bash
git checkout -b fix/invalid-trip-date
git checkout -b feat/pdf-itinerary-export
git checkout -b docs/update-installation-guide
```

Do not make changes directly on the `main` branch.

## 5. Coding Guidelines

Please follow these general guidelines:

- Follow the existing project structure and coding conventions.
- Keep changes focused on the assigned issue.
- Avoid unnecessary dependencies.
- Write readable, maintainable and reusable code.
- Handle errors and edge cases properly.
- Avoid unrelated refactoring.
- Do not introduce breaking changes without discussing them first.
- Never commit secrets or personal credentials.

### Frontend

- Use TypeScript appropriately.
- Follow existing React component patterns.
- Keep API calls and state management consistent with the existing architecture.
- Handle loading, error and empty states.
- Ensure changes remain responsive.

### Backend

- Follow the existing Spring Boot architecture.
- Keep controllers, services, repositories and DTOs appropriately separated.
- Validate incoming requests.
- Handle exceptions consistently.
- Preserve existing authentication and authorization rules.
- Avoid exposing sensitive information in API responses.

## 6. Testing Your Changes

Before submitting a pull request:

- Run the frontend and verify the affected functionality.
- Run the backend and verify the affected API endpoints.
- Run relevant existing tests.
- Check for compilation errors.
- Test important edge cases.
- Ensure existing functionality has not been unintentionally broken.

Include details of the tests you actually performed in your pull request.

Do not claim that tests passed if they were not executed.

## 7. Commit Guidelines

Use clear and descriptive commit messages.

Recommended prefixes:

- `feat:` New functionality
- `fix:` Bug fixes
- `docs:` Documentation changes
- `refactor:` Code restructuring
- `test:` Test-related changes
- `chore:` Maintenance tasks

Examples:

```bash
git commit -m "feat: add PDF itinerary export"
git commit -m "fix: handle invalid trip dates"
git commit -m "docs: improve setup instructions"
```

## 8. Submitting a Pull Request

Push your branch to your fork:

```bash
git push origin your-branch-name
```

Open a pull request against:

`gaurang2456/Voyager:main`

Your pull request should include:

- A clear title and description.
- The issue being addressed.
- A summary of the changes.
- Screenshots for UI changes, where applicable.
- Testing performed.
- Any known limitations or unfinished work.

Please keep pull requests focused and avoid combining unrelated changes.

## 9. Code Review Process

Every contribution is subject to maintainer review.

- Pull requests may be reviewed using automated tools and manual inspection.
- Automated review comments should be addressed where applicable.
- The maintainer may request changes or additional tests.
- Contributors should respond to review feedback and update their branches.
- A pull request may be closed if it does not align with the project or its requirements.

**Only the repository maintainer or an authorised collaborator can approve and merge contributions according to repository permissions.**

Submitting a pull request does not guarantee acceptance.

## 10. Reporting Bugs and Suggesting Features

For bugs, provide:

- A clear description of the problem.
- Steps to reproduce it.
- Expected and actual behaviour.
- Screenshots or error logs, if relevant.
- Your environment details.

For feature requests, explain:

- The problem you are trying to solve.
- Your proposed solution.
- How the feature would benefit Voyager users.

Discuss significant features with the maintainer before implementation.

## 11. Community Guidelines

Be respectful and constructive when interacting with other contributors.

Follow the project's Code of Conduct and help maintain a welcoming environment.

---

Thank you for helping make Voyager better!

**Happy contributing! 🌍**
