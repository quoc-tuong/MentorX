# Business Flow Registry

Status values:

- `VERIFIED`: implementation matches the reviewed product rule.
- `AT RISK`: core path exists but a confirmed defect can violate it.
- `PARTIAL`: incomplete UI, contract drift, or insufficient evidence/tests.

## Identity and Mentor Approval

Status: `VERIFIED`, with limited regression coverage.

1. A person registers as a user and authenticates.
2. Access tokens are sent as bearer tokens; browser refresh tokens are stored
   in an HttpOnly, Secure-by-default, SameSite Strict cookie scoped to
   `/api/auth`.
3. A user submits mentor application and verification information.
4. Internal reviewers approve or reject the mentor capability.
5. Approved mentor capability is additive; it does not replace USER identity.
6. Mentor-only content calls `MentorModeAccessService` to verify current user
   and approved mentor access.

Invariant: requester-supplied user IDs never grant identity.

Public route boundary:

- Authentication is the default for business APIs.
- Anonymous access is method-aware and limited to explicit auth bootstrap,
  marketplace read, taxonomy, feed/blog, preview, analytics, and payment
  callback endpoints.
- Public mentor profiles may read public reviews, rating-filtered pages, and
  aggregate rating summaries by mentor target. Review eligibility, reviewer
  history, individual review reads, and every review mutation remain
  authenticated.

## Job, Proposal, Negotiation, Contract, and Escrow

Status: `PARTIAL`; canonical negotiation terms and regression coverage remain.

1. Client creates an open job.
2. Approved mentor creates and submits one proposal for that job.
3. Client and mentor exchange negotiation offers.
4. MVP negotiated terms are only amount, deadline, and message.
5. Accepting a negotiation records accepted terms on the proposal. It does not
   create a contract and does not lock escrow.
6. Client accepts the mentor proposal.
7. Backend locks proposal/job state, creates one contract, locks client funds in
   escrow, activates the contract, closes competing proposals, and moves the
   job to in-progress.
8. Client completes the contract, releasing escrow to the mentor.
9. Cancellation or dispute paths settle or hold escrow according to the
   decision.

Verified controls:

- Negotiation acceptance does not create a contract.
- Proposal acceptance is the contract and escrow boundary.
- A partial unique database index prevents multiple active contracts per job.
- Wallet operations have operation-specific unique indexes for retries.
- Proposal and negotiation reads require the job owner, proposal mentor, or
  admin as appropriate.
- Contract-by-job reads return all contracts to the job client/admin, only the
  matching mentor contracts to a mentor, and deny unrelated users.

Confirmed risks:

- Legacy scope, duration, hourly-rate, milestone, and date fields remain active
  in both API DTOs and UI despite the MVP contract.
- Dead contract-construction code remains in negotiation service and obscures
  the actual invariant.

## Appointment Booking and Settlement

Status: `PARTIAL`; application serialization is present, database-level
concurrency coverage remains.

1. Learner selects a mentor package and requested start time.
2. Backend validates package ownership, mentor availability, blocked dates,
   learner overlap, mentor overlap, and wallet balance.
3. Booking payment is moved to appointment escrow.
4. Appointment is created in paid/booked state.
5. Completion releases escrow to the mentor.
6. Eligible cancellation refunds escrow to the learner.

Verified controls:

- Financial operation IDs are protected by a database unique index.
- Appointment list reads check self or admin ownership.
- Booking locks learner and mentor user rows in deterministic order before
  overlap checks, persistence, and escrow.
- Appointment lifecycle mutations lock the appointment row before status and
  financial checks.

Remaining evidence:

- No PostgreSQL-backed concurrent booking test currently proves that only one
  overlapping transaction commits.
- The schema has lookup indexes but no exclusion constraint for active
  appointment intervals.

## Mentor Discovery and Recommendation

Status: `PARTIAL`; deterministic profile ranking is implemented, while
request-specific retrieval and behavioral ranking remain.

1. An authenticated learner requests mentor recommendations.
2. Backend retrieves at most 100 candidates and excludes the learner, deleted
   users, inactive users, private profiles, and unapproved mentors.
3. Candidates are ranked by a versioned weighted score: domain 30%, skill
   overlap 35%, learner-language compatibility 10%, active weekly availability
   10%, and evidence-adjusted profile quality 15%.
4. The API returns the score breakdown, deterministic reason codes,
   confidence, algorithm version, and whether the result is personalized.
5. If the learner has no usable domain or skill signal, the API returns honest
   profile suggestions rather than presenting a fabricated match percentage.
6. Precomputed storage accepts only successful real-time results. Popular
   fallback results are neither cached nor persisted as personalized output.

Verified controls:

- The API limit is constrained to 1 through 50.
- The old score persistence module delegates computation to the canonical
  recommendation engine and enforces owner or internal-role access.
- Matching skills and language are evaluated against the learner, not against
  the mentor's own preferences.
- Ineligible mentors and anonymous requests cannot receive personalized scores.

Remaining work:

- There is no explicit recommendation-request model for required skills,
  desired skill level, budget range, language, or requested schedule window.
- Mentor capacity and an `acceptingMentees` state are not represented in the
  current data model, so they cannot yet be hard filters.
- Candidate retrieval uses taxonomy/profile data only. Vector retrieval,
  impression/click/conversion telemetry, and learning-to-rank are not
  implemented and should wait for sufficient production evidence.

## Course Purchase, Access, and Learning

Status: `VERIFIED` for reviewed access and endpoint-selection paths; browser E2E
coverage is still missing.

1. Public users browse published courses.
2. A learner enrolls directly only when the effective price is zero.
3. A paid course must be purchased by the authenticated learner.
4. Enrollment grants lesson access.
5. Instructor, admin, or enrolled learner can read non-preview lesson content.
6. Free-preview lessons are publicly accessible through the dedicated preview
   endpoint.
7. Enrolled learners update progress, use Q&A and quizzes, and can obtain a
   certificate when eligible.

Verified controls:

- Service-layer lesson access checks protect paid content.
- Article content is sanitized on write and sanitized again before HTML render
  in the learning page.

Verified integration:

- Public mentor profiles filter the canonical published-course catalog by
  instructor, so only that mentor's courses and document products are shown.
- Public course detail pages use published section metadata and the dedicated
  free-preview lesson endpoint. Full lessons and mentor revenue statistics stay
  behind authenticated authorization.
- The learning page waits for enrollment resolution. Anonymous and non-enrolled
  users call the free-preview endpoint; enrolled users call the protected full
  curriculum endpoint.
- Lesson-load failure has an explicit error state instead of silently rendering
  an empty learning room.

## Wallet, Deposit, Escrow, and Withdrawal

Status: `VERIFIED` for reviewed core paths; requires more concurrency tests.

1. User owns a wallet and views only own transactions unless admin.
2. Deposit order is created and completed only after gateway verification.
3. Job, course, or appointment operation creates balanced ledger entries.
4. Escrow remains held until a valid completion, cancellation, or dispute
   decision.
5. Withdrawal requires sufficient available funds and verified payout details.
6. Admin approval and completion are separated, including completed-by
   tracking.

Controls:

- Wallet rows use locking in critical mutations.
- Transaction read methods enforce owner/admin access.
- Contract, course purchase, and appointment operation unique indexes protect
  duplicate debit/credit operations.

## Chat

Status: `PARTIAL`.

The frontend supports protected chat routes and contextual job/proposal
messages. Backend contains room membership, message, block, and WebSocket
services. No focused tests exist, so room membership, subscription
authorization, attachment handling, and message enumeration remain scheduled
for a dedicated audit wave.

The `/chat/demo` route creates placeholder data and must not ship as a
production route.

## Complaint, Report, Dispute, and Review

Status: `PARTIAL`.

Complaint creation matches complainant ID to the authenticated user. Internal
admin/moderator surfaces exist, while finance powers must remain admin-only.
Dispute resolution must hold or settle escrow and is a financial critical path.

These modules have little or no focused test coverage. Evidence ownership,
review-report privacy, moderator/admin separation, and every dispute settlement
branch require endpoint and service tests before being marked verified.

## Notifications

Status: `VERIFIED`.

Users can list, count, read, and dismiss only their notifications; admin send is
admin-only. The previously suspected public notification exposure is not
present in the reviewed code.
