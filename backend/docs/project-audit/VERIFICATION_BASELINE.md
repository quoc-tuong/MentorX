# Verification Baseline

Date: 2026-07-26

## Installed Audit Skills

The following Codex skills were installed globally before review:

- `vercel-react-best-practices`
- `java-springboot`
- `code-security`

Existing `impeccable` guidance was loaded for product UI auditing.
`design-taste-frontend` is reserved for public marketing or landing surfaces and
is not the primary rule set for operational dashboards.

## Frontend

### Production Build

Command: `npm run build`  
Result: Pass

Notable output:

- 2,890 modules transformed.
- Main JS asset: about 2,598.95 KB minified, 676.35 KB gzip.
- Main CSS asset: about 233.41 KB minified, 31.25 KB gzip.
- Vite reports chunks above 500 KB.
- `authApi.ts` and `jobApi.ts` are both dynamically and statically imported, so
  dynamic imports do not create separate chunks.
- `/grid-pattern.svg` is unresolved at build time and deferred to runtime.

### Lint

Command: `npm run lint`  
Result: Pass with legacy warnings

The ESLint 8-compatible flat config now covers JS, JSX, TS, and TSX. The full
command reports 298 warnings and zero errors. `npm run lint -- --quiet` passes
and remains the strict error gate while warning debt is reduced incrementally.

### Dependency Audit

Commands: `npm audit --json`, `npm audit --omit=dev --json`  
Result: no critical vulnerabilities; direct `js-yaml` and `postcss` advisories
were patched

Remaining production audit chains include six high transitive package findings
rooted in React Query 3 and two moderate React Router findings. The direct
upgrade paths require React Query and React Router major migrations.

An attempted `brace-expansion` 5 override was rejected because minimatch 3
failed at runtime. No incompatible override remains.

### Test Coverage

No frontend test script or configured test runner was found.

## Backend

### Tests

Command: `.\mvnw.cmd -q test`  
Result: Pass

The current suite reports 54 tests across 19 test classes with zero failures,
errors, or skips.

The suite starts the full Spring context using the `dev` profile, connects to
PostgreSQL, scans 68 JPA repositories, performs schema repair checks, and runs
seed checks. This proves the reviewed environment starts, but it is not an
isolated or sufficient regression suite.

Warnings include:

- Commons Logging discovery conflict warning.
- Dynamic Byte Buddy agent warning.
- Redis repository candidate noise for JPA repositories.
- Hibernate immutable association update warnings during seed behavior.

### Dependency Resolution

Command: `.\mvnw.cmd -q dependency:tree`  
Result: Pass with no diagnostic output due quiet mode.

An OWASP dependency scan and container image scan were not run in this pass.

### Coverage Shape

Approximate source inventory:

- About 710 Java files.
- 19 test files.
- Proposal/negotiation and contract read authorization now have focused
  negative tests.
- Appointment booking lock order, overlap rejection, cancellation locking, and
  completion locking have focused unit tests.
- Mentor ranking, fallback honesty, score ownership, and feed parameter
  validation have focused tests.
- Public marketplace reads, public auth actions, and protected write/private
  route boundaries have focused Spring Security filter-chain tests.
- Chat, complaint, review, moderation, notification, payment, PostgreSQL
  concurrency, and most wallet flows still lack focused tests.

## Static Security Review

Reviewed categories:

- JWT and route security.
- Object-level authorization.
- CSRF and refresh cookie posture.
- XSS and HTML sanitization.
- Browser and repository secrets.
- SQL construction and JPA repository use.
- SSRF/path/file handling indicators.
- Financial idempotency and race conditions.
- Fake/demo runtime data.

No dynamic penetration test, DAST scan, fuzzing campaign, or production
configuration review was performed. Findings are based on reviewed source,
migrations, dependency metadata, and local baseline execution.
