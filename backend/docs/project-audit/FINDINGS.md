# Audit Findings

Severity:

- `P0`: exploitable security exposure or critical business invariant failure.
- `P1`: high-impact logic, authorization, data integrity, or production risk.
- `P2`: maintainability, UX honesty, quality, or performance risk.

## Findings

### SEC-001 - Browser-exposed AI provider credential

Severity: `P0`  
Confidence: High
Status: Code fixed on 2026-07-26; provider key rotation remains required.

Evidence:

- `mentorx-fe/src/services/geminiService.ts` reads
  `import.meta.env.VITE_GEMINI_API_KEY`.
- It calls OpenRouter directly with the credential in the Authorization header.
- `AiAssistantWidget` is mounted globally by active `App.tsx`.
- `.env.example` documents the credential as a `VITE_` variable. Vite embeds
  such values in browser assets.
- The service logs request/response fragments and user messages.

Impact: any deployed provider key can be extracted and abused; sensitive user
content may also be exposed through browser logs.

Required fix: revoke/rotate the current provider key, remove it from all Vite
variables, route AI calls through the existing backend AI endpoint, add server
rate limits and input/output caps, and remove sensitive logging.

Implemented evidence:

- FE direct-provider services and `VITE_GEMINI_API_KEY` references were removed.
- Authenticated FE chat now uses `/api/ai/chat`.
- BE owns the system prompt, provider credential, input/output caps, timeouts,
  per-user rate limit, and normalized provider errors.
- Provider request/response bodies, user messages, URLs, and masked keys are no
  longer logged.
- The local/deployed provider key still must be revoked and replaced outside
  the repository.

### SEC-002 - Proposal and negotiation BOLA

Severity: `P0`  
Confidence: High
Status: Resolved on 2026-07-26.

Evidence:

- `ProposalServiceImpl.getById`, `getByJob`, and `getByJobAndMentor` return
  proposal DTOs without participant or admin checks.
- `ProposalNegotiationServiceImpl.getByProposal` and
  `getLatestByProposal` return private bargaining history without participant
  checks.
- Controllers add no narrower method rule; route security only requires an
  authenticated request.

Impact: an authenticated user who obtains or enumerates IDs can read private
cover letters, proposed terms, negotiation messages, and participant data.

Required fix: central participant authorization for proposal reads; job owner,
proposal mentor, or admin only. Add negative tests for unrelated authenticated
users on every read shape.

Verification: `ProposalServiceImplSecurityTest` and
`ProposalNegotiationServiceImplSecurityTest` cover unrelated-user denial for
all affected read shapes.

### SEC-003 - Contract listing by job bypasses read access

Severity: `P1`  
Confidence: High
Status: Resolved on 2026-07-26.

Evidence:

- `ContractServiceImpl.getById` calls `requireContractReadAccess`.
- `ContractServiceImpl.getByJob` directly maps repository results without the
  same check.

Impact: authenticated non-participants can potentially read contract details
using a known public job ID.

Required fix: restrict the query to the current participant/admin or apply the
same access check to every result. Prefer an ownership-aware repository query.

Verification: job clients/admins receive the job contracts, mentors receive
only their own matching contracts, and unrelated users are denied by
`ContractServiceImplSecurityTest`.

### LOG-001 - Concurrent appointment double booking

Severity: `P1`  
Confidence: High
Status: Mitigated at the application service boundary on 2026-07-26; a
PostgreSQL concurrency integration test and database overlap constraint remain.

Evidence:

- Booking takes pessimistic locks on both participant user rows in stable UUID
  order before either overlap query, appointment save, or escrow lock.
- Appointment cancellation, completion, and meeting URL mutation lock the
  appointment row before reading or changing lifecycle state.
- migration `V2.21.0__create_appointments_booking_flow.sql` creates lookup
  indexes but no database constraint preventing overlapping active intervals.

Impact: concurrent valid requests can both charge escrow and create overlapping
appointments.

Remaining hardening: add a PostgreSQL-backed concurrent integration test that
proves at most one overlapping booking commits. Evaluate exclusion constraints
after checking existing production data and migration privileges.

Verification: `AppointmentServiceConcurrencyTest` verifies deterministic
participant lock order before overlap checks, no persistence/payment on an
overlap, and row locking for cancellation and completion.

### LOG-002 - Negotiation API contradicts MVP terms

Severity: `P1`  
Confidence: High

Evidence:

- Backend create/request/response DTOs still accept hourly rate, duration,
  scope, start/delivery dates, milestones, and related legacy fields.
- Frontend form and proposal screens actively validate, submit, and render some
  of those fields.
- Product rules define negotiation MVP as amount, deadline, and message only.

Impact: client and server can make decisions using different term sets, causing
ambiguous accepted contracts and inconsistent UI.

Required fix: define the canonical accepted-term DTO, stop accepting legacy
decision inputs, migrate frontend forms and displays, then remove persistence
compatibility fields only after data migration review.

### LOG-003 - Public course preview uses protected all-lessons API

Severity: `P1`  
Confidence: High

Evidence:

- Course learning routes are public in `App.tsx`.
- `CourseLearnPage` calls `getLessonsByCourse`.
- Backend `getAllLessonsByCourseId` requires instructor, admin, or enrollment.
- A dedicated public free-preview endpoint already exists but is not used by
  the learning page.

Impact: anonymous preview mode can fail or render an empty/broken learning
experience.

Required fix: use the preview endpoint for anonymous/non-enrolled users and the
full endpoint only after enrollment is known. Add explicit 401/403/error states.

Verification: `CourseLearnPage` waits for auth/enrollment resolution, selects a
preview/enrolled query key and endpoint, and renders an explicit lesson-load
error state. TypeScript build and ESLint error gate pass.

### LOG-004 - Mentor recommendation scores were fabricated or inconsistent

Severity: `P1`  
Confidence: High  
Status: Profile-ranking v1 fixed on 2026-07-26; request-specific retrieval
remains.

Evidence:

- The active feed compared mentor languages to the mentor's own preferred
  language and treated a non-empty availability string as schedule fit.
- The legacy matching service persisted a constant `0.75` score.
- Popular fallbacks used synthetic scores and could be stored as personalized
  feed data.
- The UI described all results as high-confidence matches and labeled every
  mentor skill as a matching skill.

Impact: learners could be shown unsupported match claims, while different
endpoints returned incompatible scores for the same mentor.

Verification:

- One canonical, versioned engine now performs eligibility filtering and
  deterministic profile ranking with a returned score breakdown.
- The legacy persistence service delegates to that engine and enforces
  object-level access.
- Fallbacks are explicitly non-personalized and are not cached or persisted.
- The UI distinguishes matching skills from expertise and does not show a
  percentage without learner profile signals.
- Focused ranking, authorization, and controller tests pass.

Remaining work: introduce a validated recommendation-request model before
adding hard budget, requested-window, skill-level, capacity, or vector filters.

### SEC-004 - Known frontend dependency vulnerabilities

Severity: `P1`  
Confidence: High

Status: Partially mitigated on 2026-07-26.

`npm audit fix` upgraded the direct `js-yaml` and `postcss` chains. Remaining
high findings originate from the legacy React Query 3 dependency chain through
`broadcast-channel`, `rimraf`, `glob`, `minimatch`, and `brace-expansion`.
Two moderate React Router findings remain. Safe resolution requires tested
React Query and React Router major migrations; forcing `brace-expansion` 5 into
the old minimatch chain was verified incompatible and was not retained.

### SEC-005 - Broad public URL matchers are fragile

Severity: `P1`  
Confidence: Medium
Status: Resolved on 2026-07-26.

`SecurityConfig` previously permitted broad patterns including `/api/jobs/**`,
`/api/mentors/**`, `/api/courses/**`, `/api/system/**`, and `/api/auth/**`,
relying on method annotations and service checks for mutations. A new or missed
annotation could silently publish an endpoint.

Resolution: public business routes are now split into explicit GET and POST
allowlists. Marketplace writes, owner/admin reads, sensitive auth routes, and
future endpoints fall through to authenticated-by-default handling. Service
ownership checks remain mandatory.

Verification: `SecurityConfigPublicRoutesTest` covers representative public
marketplace reads and auth bootstrap, plus anonymous rejection for marketplace
mutations, private/admin reads, sensitive auth routes, and an unknown future
auth endpoint. It also permits only the target-scoped mentor review list needed
by public profiles while rejecting anonymous review-by-ID, reviewer-history,
and eligibility reads.

### ARCH-001 - Global heuristic API response normalization

Severity: `P1`  
Confidence: High
Status: Resolved as an executable baseline on 2026-07-26.

`mentorx-fe/src/api/client.ts` recursively mutates arbitrary response data and
guesses the meaning of generic `id` fields from nearby properties. It uses
`any` and can mask backend contract changes.

Required fix: remove global domain guessing. Normalize only response envelopes
globally; map each domain in typed endpoint adapters.

### QUAL-001 - Frontend lint gate is broken

Severity: `P1`  
Confidence: High

- `npm run lint` passes the obsolete `--ext` flag while using flat config.
- Running ESLint directly fails because `eslint.config.js` imports
  `eslint/config`, which is not exported by installed ESLint 8.57.1.

Impact: CI cannot enforce frontend rules.

Verification: the ESLint 8-compatible flat config now lints JS/JSX/TS/TSX.
`npm run lint -- --quiet` passes with zero errors. The full lint command exposes
298 legacy warnings for incremental cleanup.

### QUAL-002 - Critical flows lack regression tests

Severity: `P1`  
Confidence: High

The backend has about 710 Java files and now 19 test files. Appointment
concurrency, proposal/negotiation authorization, contract authorization, and
selected wallet and recommendation security rules have focused unit coverage.
Public/private route boundaries also have focused Spring Security coverage.
Chat, complaint, review, moderation, notification, payment, database-level
concurrency, and most wallet transitions remain uncovered. The frontend has no
test script or configured test runner.

### UX-001 - Demo, fake, and incomplete runtime surfaces

Severity: `P2`  
Confidence: High

- Active `/chat/demo` creates placeholder content.
- `/profile/proposals` and `/profile/payments` are active Coming Soon routes.
- Complaint mocks ship in `public` and can be enabled by an environment flag.
- Inactive `App.jsx` contains fake landing metrics, mentors, and testimonials.

Required fix: remove dead entrypoints; build-time exclude demos and mocks; hide
unimplemented navigation or replace it with honest empty states backed by real
APIs.

### UX-002 - No frontend design contract and inconsistent content quality

Severity: `P2`  
Confidence: High
Status: Partially remediated on 2026-07-26

`mentorx-fe/DESIGN.md` now defines the product register, responsive breakpoints,
layout rules, touch targets, motion behavior, and mobile content priorities.
Shared shells, navigation drawers, high-risk modals, chat, and course learning
now follow that responsive contract. A live route audit covering user, mentor,
admin, moderator, and public surfaces at 320, 768, and 1440 pixels is stored in
`mentorx-fe/docs/RESPONSIVE_AUDIT.md`. UI code still contains mojibake, mixed
English/Vietnamese, hardcoded labels outside i18n, repeated indigo dashboard
styling, and very heavy font weights. These remaining issues continue to
weaken trust and visual consistency.

Remaining fix: migrate legacy screens to the contract while correcting copy,
i18n, and repeated dashboard styling.

### PERF-001 - Oversized frontend bundle

Severity: `P2`  
Confidence: High

Production build succeeds but emits one JavaScript asset of about 2.60 MB
minified and 679 KB gzip. Existing dynamic imports are neutralized by static
imports for some modules.

### ARCH-002 - Misleading dead and duplicate code

Severity: `P2`  
Confidence: High

- Inactive `App.jsx` and `main.jsx` remain in source.
- Negotiation service retains dead contract-building and proposal-closing
  methods that are no longer called.
- Appointment service does not follow the project service interface pattern.

### OPS-001 - Backend tests are coupled to the dev database

Severity: `P2`  
Confidence: High

The Spring context test activates `dev`, connects to PostgreSQL, applies schema
repair routines, and runs seed checks. This is slow, noisy, environment
dependent, and unsuitable as the only integration baseline.

## Verified Protections

The audit explicitly verified these controls to avoid reopening stale findings:

- Accepting negotiation terms does not create a contract or lock escrow.
- Client proposal acceptance is the contract creation and escrow lock boundary.
- Wallet transaction reads enforce owner/admin access.
- Financial operation unique indexes protect contract, course, and appointment
  retries.
- Notification reads and mutations enforce ownership; sends are admin-only.
- Paid lesson content is protected in the backend service.
- Rich article HTML is sanitized in the reviewed course and blog render paths.
- Refresh-token cookie settings and bearer access tokens make the current
  stateless CSRF posture materially different from cookie-authenticated APIs.
- No committed production secret was confirmed by the static scan.
