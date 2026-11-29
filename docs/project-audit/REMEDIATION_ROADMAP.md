# Remediation Roadmap

No wave should mix unrelated product redesign with a security-critical repair.
Each wave must include tests and update this audit.

## Progress as of 2026-07-26

Completed:

- Wave 0 lint compatibility and strict zero-error gate.
- Wave 1 proposal, negotiation, and contract read authorization with focused
  negative tests.
- Wave 1 AI browser-secret removal, authenticated backend proxy, input/output
  caps, timeout, per-user rate limit, and safe provider error logging.
- Wave 1 exact method-aware public endpoint allowlist with filter-chain tests.
- Wave 4 public/enrolled course lesson endpoint selection.
- Direct `js-yaml` and `postcss` dependency patches.
- Wave 2 application-level appointment booking serialization and pessimistic
  locking for lifecycle mutations.

Still open:

- External OpenRouter provider key revocation and rotation.
- Frontend test runner and isolated backend integration profile.
- Appointment PostgreSQL concurrency tests/constraint hardening, canonical
  negotiation terms, typed API normalization, React Query/Router migrations,
  and bundle splitting.

## Wave 0 - Restore Engineering Gates

Scope:

- Repair ESLint package/config/script compatibility.
- Add a frontend test runner and route/API adapter test baseline.
- Split backend unit tests from database integration tests.
- Add test profiles with isolated PostgreSQL or Testcontainers.
- Reduce SQL and repository bootstrap noise in tests.

Exit criteria:

- FE typecheck, lint, unit tests, and production build run in CI.
- BE unit and integration suites run deterministically without a developer DB.

## Wave 1 - Emergency Security Boundary

Scope:

- Revoke and rotate the browser-exposed AI provider key.
- Move all AI traffic to the backend AI service.
- Remove sensitive AI logs and add rate limiting, input caps, timeouts, and
  provider error normalization.
- Add participant authorization to proposal and negotiation reads.
- Add participant authorization to contract-by-job reads.
- Narrow broad public security matchers to exact public endpoints.

Exit criteria:

- No provider secret is present in browser source, bundle, or environment names.
- Unrelated authenticated users receive 403 or 404 for every private proposal,
  negotiation, and contract read endpoint.
- Authorization regression tests cover owner, participant, admin, moderator,
  unrelated user, and anonymous caller where applicable.

## Wave 2 - Financial and Scheduling Concurrency

Scope:

- Serialize mentor and learner appointment slot creation.
- Define behavior for simultaneous booking, cancellation, completion, and retry.
- Keep wallet idempotency constraints and translate database conflicts into
  stable domain errors.
- Audit every dispute settlement branch and moderator/admin finance separation.

Exit criteria:

- Concurrent booking tests prove at most one overlapping active appointment.
- Every financial state transition is atomic, balanced, idempotent, and covered
  by rollback tests.

## Wave 3 - Canonical Proposal and Contract Terms

Scope:

- Introduce one canonical accepted-term model: amount, deadline, and message.
- Update BE validation and response mapping.
- Update FE create, counteroffer, list, detail, and contract summary screens.
- Remove dead contract creation logic from negotiation service.
- Preserve legacy columns only as migration compatibility, not decision inputs.

Exit criteria:

- FE and BE contract tests agree on the three canonical terms.
- Accepting negotiation never creates contract/escrow.
- Client proposal acceptance always uses the latest accepted terms.

## Wave 4 - Course Preview and Product Honesty

Scope:

- Separate public free-preview fetching from enrolled curriculum fetching.
- Add explicit locked, unauthenticated, forbidden, loading, empty, and failure
  states.
- Remove production demo routes, mock switches, and stale entrypoints.
- Replace Coming Soon navigation with real functionality or hide it.

Exit criteria:

- Anonymous users can view only designated free-preview lessons.
- Paid content remains inaccessible without enrollment.
- Production builds contain no demo data path or fake testimonial/stat content.

## Wave 5 - Frontend Contract and Design System

Scope:

- Create `DESIGN.md` from the Mentor X product context.
- Define typography, color, spacing, density, state, motion, accessibility,
  responsive, localization, and content rules.
- Remove global heuristic API normalization and migrate adapters to typed
  domain mappings.
- Fix mojibake and move user-facing copy into i18n.
- Refine operational workspaces around state and next actions, not generic
  dashboard cards.

Exit criteria:

- Core flows pass keyboard, contrast, responsive, empty/error-state, and
  localization review.
- No global `any` response transformation remains.
- UI changes follow the committed design contract.

## Wave 6 - Dependency and Performance Hardening

Scope:

- Upgrade high-risk npm dependencies.
- Plan and test React Router major migration instead of applying it blindly.
- Add backend dependency and container scanning.
- Route-level code split the frontend and resolve mixed static/dynamic imports.
- Establish bundle budgets.

Exit criteria:

- No high or critical known dependency vulnerability remains.
- Initial JavaScript meets an agreed route budget and CI detects regressions.

## Recommended First Implementation Slice

Start with Wave 1 in two small pull requests:

1. Backend participant authorization plus tests for proposal, negotiation, and
   contract reads.
2. Backend AI proxy hardening plus frontend migration and provider key rotation.

These repairs reduce direct exposure without changing the negotiation product
model or redesigning the UI.
