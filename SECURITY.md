# Security Policy

## Reporting a Vulnerability Privately

Keeping Voyager users and deployments safe is a top priority.

If you discover a security vulnerability in Voyager, **please report it privately** to the project maintainer instead of opening a public GitHub issue, discussion or pull request.

- **Maintainer Contact**: [https://github.com/gaurang2456](https://github.com/gaurang2456)
- You can also use **GitHub Private Vulnerability Reporting** under the repository's **Security -> Advisories** tab if enabled.

## Why Not Use Public Issues?

Reporting security bugs in public issues exposes active users and hosted instances before a patch is built, tested and deployed. Private reporting lets the maintainer verify the issue and release a fix safely first.

## What to Include in Your Report

Please provide enough detail to reproduce and assess the vulnerability accurately:

- Affected component, endpoint, file path or commit/version
- Clear step-by-step reproduction instructions or a minimal proof of concept
- Potential security impact (for example: authentication bypass, unauthorized data access, secret exposure or file-upload abuse)
- Any relevant configuration or environment details needed to reproduce (with real credentials redacted)
- Suggested remediation or patch ideas, if you have them

## How Maintainers Handle Reports

When a private report is received, the maintainer will:

1. Acknowledge and triage the report as promptly as reasonably possible.
2. Reproduce the issue and evaluate affected endpoints, versions and deployments.
3. Develop, test and verify a fix privately before making vulnerability details public.
4. Coordinate any required configuration or credential-rotation guidance alongside the fix.

Please avoid accessing, modifying or exfiltrating another user's data or production systems while testing.
