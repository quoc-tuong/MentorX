# MentorX Performance, Scalability, and Abuse-Resistance Audit

Date: 2026-07-26

Status: Phase 1 audit and Phase 2 quick wins complete. Phase 3 protection is
next.

## 1. Executive summary

MentorX is currently a Spring Boot modular monolith backed by PostgreSQL, with a
React 18/Vite single-page application. This remains the right deployment shape
for the current system. The audit found no evidence that microservices,
Kubernetes, or Keycloak would solve the most important current bottlenecks.

The highest-priority issue is a server-side request forgery (SSRF) and resource
exhaustion path in course PDF preview. The next group of risks comes from
unbounded page sizes, missing request throttling, repeated frontend polling,
request fan-out, external HTTP calls without timeouts inside database
transactions, missing logical idempotency for payment/booking creation, and
schema migration/index drift.

The recommended implementation order is:

1. Close the critical SSRF/resource-exhaustion path.
2. Reduce avoidable frontend requests and cap response sizes.
3. Make external calls and database transactions bounded.
4. Add narrow, measurable cache policies.
5. Correct query shape and establish controlled schema migrations.
6. Add differentiated rate limits and logical idempotency.
7. Batch scheduled work and add operational metrics.
8. Load test before changing pool sizes or scaling horizontally.

## 2. Scope and method

The audit covered:

- Approximately 831 backend files, 58 controllers, 68 repositories, 98
  entities, and 475 request mappings discovered during application startup.
- Approximately 280 frontend files, React Query usage, page-level data loading,
  polling, pagination, and request fan-out.
- Spring Security, authentication, refresh tokens, payments, wallet, booking,
  chat, course documents, scheduled jobs, caching, PostgreSQL schema/indexes,
  HikariCP, Docker, and observability.
- Existing project audit documents and safeguards already implemented.
- Local builds, tests, endpoint probes, PostgreSQL catalog inspection, and a
  small warm-cache HTTP benchmark.

Limitations:

- The local database is very small: 18 users, 6 mentors, 14 jobs, 0
  appointments, and 7 reviews.
- Local latency is not production capacity evidence.
- There is no representative k6/JMeter/Gatling scenario yet.
- There is no sustained-load CPU, heap, GC, Hikari pending-thread, cache
  hit-rate, or PostgreSQL wait-event measurement.
- Index proposals below are candidates, not instructions to add every index
  blindly. Each must be validated with representative data and `EXPLAIN
  (ANALYZE, BUFFERS)`.

## 3. Current architecture

### Frontend

- React 18 and Vite SPA.
- React Query for server state.
- Axios-based API clients.
- Route-level lazy loading is already present.
- `refetchOnWindowFocus` is globally disabled.
- Authentication refresh uses a single-flight mechanism.

### Backend

- Java 21 target and Spring Boot 3.2.5.
- Modular monolith organized by feature.
- Spring MVC, Spring Data JPA, PostgreSQL, optional Redis, and scheduled jobs.
- JWT authentication, wallet ledger, external payment gateways, course,
  booking, job, mentor, review, chat, and recommendation modules.

### Deployment

- Docker Compose includes application, PostgreSQL, Redis, pgAdmin, and MailHog.
- Production profile uses `ddl-auto: validate`.
- Development and Docker profiles currently use `ddl-auto: update`.

## 4. Verification baseline

### Backend tests

Command:

```text
.\mvnw.cmd test
```

Result:

- 54 tests passed.
- Runtime: 39.493 seconds.
- Important caveat: the test context used the `dev` profile, connected to the
  configured PostgreSQL database, ran schema initialization, and executed sample
  seed logic. The pass result is therefore not an isolated test result.

### Frontend checks

Commands:

```text
npm run build
npm run lint
```

Results:

- Production build passed in 11.64 seconds.
- Main JS: 404.26 KB raw / 126.75 KB gzip.
- Main CSS: 244.83 KB raw / 32.86 KB gzip.
- Chart chunk: 340.20 KB raw / 102.18 KB gzip.
- Lint exited successfully with 0 errors and 287 warnings.
- The warnings are mainly unused code and React hook dependency warnings. They
  are technical debt, but they are not all runtime performance defects.

### Local HTTP sample

Method: 50 warm local GET requests per endpoint, concurrency 10.

| Endpoint | p50 | p95 | Max | Response |
| --- | ---: | ---: | ---: | ---: |
| `GET /api/jobs?page=0&size=20` | 20.30 ms | 37.63 ms | 44.11 ms | 19,590 B |
| `GET /api/jobs?...keyword=Spring` | 9.58 ms | 16.20 ms | 20.28 ms | 4,576 B |
| `GET /api/mentors?page=0&size=20` | 39.79 ms | 69.63 ms | 73.46 ms | 8,054 B |

These figures are only a reproducible local baseline. They do not prove that the
system meets a production SLO.

## 5. Findings summary

| ID | Severity | Finding |
| --- | --- | --- |
| SEC-01 | Critical | SSRF and unbounded synchronous PDF processing |
| OPS-01 | High | Integration tests mutate the configured development database |
| API-01 | High | No global or endpoint-group request rate limiting |
| API-02 | High | Unbounded page size is accepted across many endpoints |
| PAY-01 | High | Payment and booking creation lack logical idempotency |
| NET-01 | High | Shared external HTTP client has no timeouts |
| TX-01 | High | External network calls occur inside database transactions |
| FE-01 | High | Global header and dashboard polling create permanent baseline load |
| CHAT-01 | High | Chat repeatedly downloads full pages and can miss newest messages |
| JPA-01 | High | Mentor list mapping performs avoidable per-row database work |
| JPA-02 | High | Review mapping performs multiple per-row queries |
| DB-01 | High | Schema migrations are not controlled and deployed indexes have drifted |
| JOB-01 | High | Scheduled jobs use unpaged scans and long transactions |
| OBS-01 | High | No production-grade load test or Prometheus registry |
| FE-02 | Medium | Several pages create N+1 API request fan-out |
| FE-03 | Medium | Complaint mentor search can query on every keystroke |
| FE-04 | Medium | Public mentor profile performs up to seven parallel requests |
| API-03 | Medium | Appointment history endpoints return unbounded lists |
| AUTH-01 | Medium | Refresh tokens are reused instead of rotated |
| BOOK-01 | Medium | Booking race protection is not verified against real PostgreSQL concurrency |
| PAY-02 | Medium | Repeated successful VNPay callback can be reported as an error |
| CACHE-01 | Medium | Spring cache annotations are inactive in default and Docker profiles |
| ASYNC-01 | Medium | Email execution is bounded but not durable or observable |
| INFRA-01 | Medium | Docker Compose is unsafe as a production deployment definition |
| POOL-01 | Medium | Hikari pool sizes are configured without a connection budget |
| SEARCH-01 | Medium | Mentor search is unpaged and uses broad `%term%` matching |
| API-04 | Low | Mentor sort field is not restricted to an allowlist |
| CACHE-02 | Low | In-memory cache expiry is access-driven and can retain stale keys |
| FE-05 | Low | Query key fragmentation can duplicate balance requests |
| QUALITY-01 | Low | Frontend has 287 lint warnings |

## 6. Detailed findings

### SEC-01 - SSRF and unbounded PDF processing

Evidence:

- `CourseDocumentServiceImpl.openDocumentStream()` accepts an `http` or `https`
  lesson `resourceUrl` and calls `URI.create(...).toURL().openStream()`.
- File:
  `src/main/java/com/mentorx/api/feature/course/service/impl/CourseDocumentServiceImpl.java:181`
- The request has no host allowlist, private/loopback/link-local address
  rejection, redirect validation, connect timeout, read timeout, or response
  size limit.
- `buildDocumentPayload()` loads the complete PDF with PDFBox, watermarks every
  page, and writes the complete result to a `ByteArrayOutputStream` on a servlet
  request thread.
- Lesson create/update DTOs only constrain URL length.
- The lesson preview route can be public for previewable content.

Cause:

- A mentor-controlled URL is treated as a trusted server-side document source.
- CPU, memory, remote I/O, and PDF complexity are not bounded.

Impact:

- Access to internal services or cloud metadata through SSRF.
- Servlet thread starvation through slow remote responses.
- Heap pressure or out-of-memory failure through large or adversarial PDFs.
- A public preview can amplify the resource cost.

Required remediation:

- Prefer a first-party stored object ID instead of an arbitrary URL.
- If remote URLs remain necessary, allowlist HTTPS origins, resolve DNS, reject
  loopback/private/link-local/metadata ranges, and validate every redirect.
- Use explicit connect/read timeouts, maximum bytes, MIME validation, maximum
  pages, and parser limits.
- Rate-limit preview and move expensive transformation to a bounded worker or
  precompute it at upload time.

### OPS-01 - Tests mutate the configured development database

Evidence:

- `src/test/java/com/mentorx/api/MentorxBeApplicationTests.java` uses
  `@SpringBootTest` without an isolated test profile.
- The test run selected `dev`, connected to PostgreSQL, ran
  `DatabaseInitializationRunner`, applied ensure-DDL operations, and executed
  seed writes.

Impact:

- Developer or CI data can be modified by an ordinary test command.
- Tests are environment-dependent and cannot be trusted as repeatable.

Required remediation:

- Add a `test` profile with Testcontainers PostgreSQL.
- Disable sample seeding and runtime schema initialization in tests.
- Build schema from controlled migrations and clean state between scenarios.

### API-01 - Missing differentiated request rate limits

Evidence:

- Spring Security has no general limiter filter.
- Current limiting is restricted to outbound AI requests and a local
  email-based login failure map.
- Login protection is per-process, keyed only by normalized email, and expired
  keys are cleaned only when that same email is accessed.
- Public or expensive routes such as auth, search, analytics view, PDF preview,
  and payment creation have no request-level limiter.

Impact:

- Credential abuse, enumeration, search scraping, callback noise, database
  amplification, and resource exhaustion.
- Per-instance state becomes inconsistent after horizontal scaling.

Required remediation:

- Introduce endpoint-group policies with 429 responses, `Retry-After`, metrics,
  and trusted proxy handling.
- Prefer authenticated user ID as the primary key and trusted client IP as a
  secondary key.
- A local token bucket is acceptable for one instance; use Redis-backed state
  before multiple application instances.

Draft policy, subject to load-test tuning:

| Route group | Initial policy |
| --- | --- |
| Login | 5/min/IP plus 5 failed attempts/account/15 min |
| Register/forgot/verification send | 3-5/hour/IP and account |
| Public list/search | 60/min/IP with a short burst of 10 |
| PDF preview | 10/min/IP or authenticated user |
| Upload | 10/10 min/user |
| Chat send | 30/min/user |
| Booking/payment create | 5/min/user plus idempotency |
| Analytics view | 60/min/IP plus event deduplication |

### API-02 - Unbounded page sizes

Evidence:

- Many controllers directly call `PageRequest.of(page, size)`.
- No global `spring.data.web.pageable.max-page-size` was found.
- Request DTO/controller parameters do not consistently use `@Max`.
- Runtime probes returned HTTP 200 for:
  - `GET /api/jobs?page=0&size=100000`
  - `GET /api/mentors?page=0&size=100000`
- The frontend currently requests up to 1,000 jobs and commonly requests 100
  rows for dashboard/list flows.

Impact:

- A single public request can allocate a very large result set and response.
- Query, serialization, network, and browser costs are multiplied.

Required remediation:

- Add one centralized page validator and endpoint-specific limits.
- Suggested defaults: 20-50 for public lists and at most 100 for administrative
  exports that are not implemented as streaming jobs.
- Return a validation error instead of silently allocating excessive pages.

### PAY-01 - Missing logical idempotency

Evidence:

- Payment create routes:
  - `POST /api/v1/payment/vnpay/create`
  - `POST /api/v1/payment/momo/create`
  - `POST /api/v1/payment/payos/create`
- Booking create route: `POST /api/appointments`.
- No `Idempotency-Key` is accepted or persisted.
- Existing unique constraints protect generated gateway transaction identifiers,
  not two retries of the same logical client operation.
- Frontend loading buttons reduce double-clicks but do not cover retries,
  timeouts, multiple tabs, or process restarts.

Impact:

- Duplicate gateway orders and ambiguous retry behavior.
- A booking retry after an uncertain response returns a conflict rather than
  replaying the original result.

Required remediation:

- Persist a hashed idempotency key scoped to user, operation, and request hash.
- Enforce uniqueness in PostgreSQL.
- Replay the original status and response for an identical retry.
- Reject reuse of the same key with a different request body.

### NET-01 and TX-01 - Unbounded external I/O inside transactions

Evidence:

- `RestConfig` returns `new RestTemplate()` without connect/read timeouts:
  `src/main/java/com/mentorx/api/common/config/RestConfig.java:11`.
- Payment, authentication, Cloudinary, and exchange-rate integrations use
  unbounded or independently constructed clients.
- MoMo and PayOS creation methods are transactional while calling external
  providers.
- Exchange-rate refresh can call an external provider inside a transaction that
  creates a deposit order.
- PayOS return handling can query the provider while a transaction is open.

Impact:

- Slow providers hold servlet threads and database connections.
- Hikari exhaustion can cascade into unrelated endpoints.
- Transaction outcome becomes coupled to a remote timeout.

Required remediation:

- Create provider-specific HTTP clients with explicit timeouts and metrics.
- Do not blindly retry non-idempotent payment operations.
- Persist a short `PENDING/INITIATING` state, commit, call the provider, then
  update state in a second short transaction.
- Add reconciliation for uncertain outcomes.
- Add circuit breaking only after failure semantics are defined per provider.

### FE-01 - Permanent polling load

Evidence:

- `src/components/AppHeader.tsx:70` fetches chat rooms every 30 seconds.
- `src/components/AppHeader.tsx:76` fetches wallet balance every 30 seconds.
- The header is present across authenticated public pages.
- Mentor layout and several dashboard pages add 15-30 second polls.

Impact:

- Every active authenticated tab creates permanent backend traffic even when the
  user is idle.
- Static extrapolation: two 30-second header polls equal four requests per
  minute per active tab. At 10,000 active tabs this is approximately 667
  requests/second before business traffic. This is arithmetic, not a measured
  capacity result.

Required remediation:

- Invalidate/refetch wallet balance after wallet mutations and on explicit
  focus/reconnect instead of polling globally.
- Expose a lightweight unread-count endpoint or event stream instead of loading
  complete room pages.
- Pause all polling when the document is hidden.

### CHAT-01 - Full-page chat polling and incorrect page direction

Evidence:

- `ChatListPage` loads up to 50 rooms every 10 seconds and 100 messages every 4
  seconds.
- `ContextualChatDrawer`, `MentorMessagesPage`, and `AdminSupportPage` load 100
  messages every 5 seconds.
- The backend message query orders ascending and requests page 0.

Impact:

- The oldest 100 messages are repeatedly transferred.
- Once a room exceeds 100 messages, new messages may not be in page 0.
- Request and serialization cost grows across every open chat tab.

Required remediation:

- Short term: query latest messages descending, reverse for display, and poll
  incrementally using `afterMessageId` or `sentAfter`.
- Medium term: use WebSocket/SSE for chat events and retain cursor-based REST
  history.
- Do not use Spring's in-memory simple broker across multiple application
  instances without a shared broker.

### JPA-01 - Mentor list N+1 and private over-mapping

Evidence:

- Mentor list/search/featured flows map every entity through
  `MentorProfileServiceImpl.toResponse`.
- The mapper queries the default bank account per mentor.
- It maps user roles and user-mode relations that may initialize lazy
  associations.
- The controller later strips the response down to public fields.

Impact:

- Private payout and role data are loaded for public cards and discarded.
- Query count grows with result count.
- The local mentor list p95 was already higher than the job list despite only
  six mentor rows.

Required remediation:

- Add a dedicated public mentor-card projection containing only public columns.
- Fetch the user/public mentor fields in one query.
- Never load payout information for public list endpoints.

### JPA-02 - Review list N+1

Evidence:

- Review page mapping resolves the current user through the database for each
  review.
- It queries the current user's vote per row.
- It resolves the target title per row.
- A batch repository method for votes already exists but is not used.

Impact:

- Query count scales as multiple operations per review row.

Required remediation:

- Resolve the current user once.
- Batch-load votes by review IDs.
- Use a projection/join for target display data or store an immutable display
  snapshot where business rules allow it.

### DB-01 - Migration and index drift

Evidence:

- No Flyway or Liquibase runtime dependency is present.
- There are 33 SQL migration files with duplicate version numbers.
- `DatabaseInitializationRunner` mixes initial schema creation with ad hoc
  startup DDL.
- `dev` and `docker` use Hibernate `ddl-auto: update`.
- The local database has 105 tables and 358 indexes, but important expected
  indexes are absent.
- Local `jobs` has only its primary key index.
- The `jobs.search_vector` column exists, but its expected GIN index is absent.
- Current job search computes `to_tsvector` from the title and combines it with
  `ILIKE`; it does not use the generated search vector consistently.
- Local plans on the small database use sequential scans and sorts.

Impact:

- Schema state depends on startup order and environment history.
- Production validation can pass or fail differently from development.
- Index scripts in source are not proof that deployed databases contain them.

Required remediation:

- Establish Flyway only after renumbering duplicate versions and defining a
  baseline for existing databases.
- Stop runtime ad hoc DDL and remove `ddl-auto: update`.
- Verify migration state in CI.
- Add indexes only after representative query plans confirm them.

Candidate indexes/query changes to validate:

| Area | Candidate |
| --- | --- |
| Open job list | Partial/composite index on active, not-deleted jobs and publish time |
| Job search | Generated `search_vector` GIN used directly; `pg_trgm` only if `ILIKE` remains |
| Mentor list | Status/public columns and a public projection query |
| Bank account | `(user_id, is_default)` |
| Refresh token | `(user_id, revoked_at)` and expiry cleanup index |
| Wallet history | Wallet/user plus created-time ordering |
| Appointment | Mentor/user, active status, and time-range plan validated with realistic data |

### JOB-01 - Unpaged scheduled work and long transactions

Evidence:

- `FeedPrecomputationJob.recalculateAllFeeds()` is transactional, loads all
  active users with `Pageable.unpaged()`, and processes sequentially.
- Its `BATCH_SIZE` constant is not used for database paging.
- `WalletCronService.releasePendingBalances()` processes an unpaged list in one
  transaction.
- Earnings aggregation performs repeated per-user/per-course reads and writes.
- No distributed scheduler lock was found.

Impact:

- Memory and transaction duration grow with platform size.
- One failed item can affect a large transaction.
- Multiple application instances can execute the same scheduled work.

Required remediation:

- Page by stable IDs, process bounded batches, and commit per batch/item.
- Use claim/lock semantics such as `SKIP LOCKED` where appropriate.
- Make every job operation idempotent.
- Add job duration, item count, failure count, lag, and retry metrics.
- Add a scheduler lock only when multiple instances are introduced.

### FE-02 - Frontend request fan-out

Evidence:

- `MyCoursesPage` loads enrollments and reviews, then issues one course-detail
  request per enrollment.
- `UserRequestDetailPage` requests latest negotiation once per proposal.
- `MentorContractsPage` requests job details once per unique job.
- `MyJobsPage` requests up to 1,000 rows and filters/sorts in the browser.
- Several mentor pages request 100 rows instead of using real pagination.

Impact:

- Page load request count and backend query load grow with result count.

Required remediation:

- Return enriched summary DTOs or add explicit batch endpoints.
- Add server-side pagination/filtering/sorting.
- Do not compensate for missing fields with per-row detail requests.

### FE-03 and SEARCH-01 - Search amplification

Evidence:

- Complaint mentor selection can fetch 100 approved mentors before the dropdown
  is opened.
- Empty or short terms trigger broad list requests.
- Terms of at least two characters query the backend on every keystroke without
  debounce.
- Backend mentor search returns a `List`, not a page, and uses broad
  `%query%` matching.

Required remediation:

- Enable the query only while the selector is open.
- Debounce 300-400 ms, require at least two characters, cancel stale requests,
  and return the top 20 paged results.
- Validate trigram/full-text index strategy with realistic data.

### FE-04 - Public mentor profile fan-out

Evidence:

- The profile page performs up to seven calls for profile, packages, courses,
  availability, assets, saved status, and review eligibility.
- Public subresources use the default stale behavior instead of a deliberate
  cache policy.

Required remediation:

- Consider one public profile aggregate DTO for stable public sections.
- Keep personalized saved/review eligibility state separate.
- Use explicit 1-5 minute frontend/server cache policies for stable public data.
- Do not cache booking availability for long periods.

### API-03 - Unbounded appointment histories

Evidence:

- `GET /api/appointments/me` and `GET /api/appointments/mentor/me` return
  complete `List` results.
- Legacy user/mentor appointment routes also return complete lists.
- Repository methods order all matching appointments without a `Pageable` or
  date window.

Impact:

- Schedule and review-related pages become slower and allocate more memory as a
  user's appointment history grows.

Required remediation:

- Add cursor/page pagination and optional date windows.
- Keep a temporary compatibility path only if an existing consumer cannot be
  migrated in the same release.

### AUTH-01 - Refresh token reuse

Evidence:

- Refresh validation returns the same raw refresh token.
- There is no rotation, token family, or reuse detection.
- Token lookup is unique by hash, but user/revocation/expiry access paths are not
  indexed for cleanup and bulk revocation.

Impact:

- A stolen refresh token remains replayable until expiry or explicit
  revocation.

Required remediation:

- Rotate on every successful refresh.
- Revoke the previous token atomically.
- Detect reuse within a token family and revoke the family.
- Rate-limit refresh requests.

### BOOK-01 - Booking concurrency residual risk

Existing protection:

- Booking locks learner and mentor user rows in stable UUID order before overlap
  checks and escrow operations.

Residual risk:

- There is no PostgreSQL exclusion constraint preventing overlapping active time
  ranges.
- The current concurrency test validates service lock ordering with mocks, not
  two real transactions against PostgreSQL.

Required remediation:

- Add Testcontainers concurrency tests first.
- Consider a range exclusion constraint only after status and cancellation
  semantics are modeled correctly.

### PAY-02 - VNPay callback retry semantics

Evidence:

- Signature, amount, order locking, and gateway transaction uniqueness are
  present.
- A repeated successful callback can encounter the existing transaction check
  before the completed-order check and return code 99.

Impact:

- Funds are protected from duplicate credit, but a legitimate provider retry can
  be reported as a system error and create reconciliation noise.

Required remediation:

- Return success for the same completed order and same transaction ID.
- Reject a conflicting transaction ID for an already completed order.
- Add callback replay integration tests.

### CACHE-01 - Cache annotations inactive in common profiles

Evidence:

- `@EnableCaching` is declared on `RedisConfig`, which is active only under the
  `redis` profile.
- Docker activates only the `docker` profile.
- `DashboardServiceImpl` uses `@Cacheable`, but annotation-based caching is not
  enabled in default/dev/docker unless `redis` is also active.
- Feed caching uses a separate custom cache service and is not affected by this
  specific issue.

Required remediation:

- Move cache enablement to a profile-neutral configuration.
- Use a bounded local cache for one instance and Redis for shared multi-instance
  state.
- Every cache requires an owner, key design, TTL, maximum size, invalidation
  rule, and hit/miss metric.

Draft cache policy:

| Data | Initial TTL | Notes |
| --- | ---: | --- |
| Skill/category taxonomy | 10-30 min | Invalidate on admin mutation |
| Public mentor stable profile | 1-5 min | Keep personalized state separate |
| Public job list/search | 15-60 sec | Only after query correction; invalidate on publish/status |
| Dashboard summary | 5 min | Existing intent; verify annotation activation |
| Unread count | 5-15 sec | Prefer event-driven invalidation |
| Wallet balance | No broad cache | Refetch after ledger mutation |
| Booking availability | 15-30 sec max | Revalidate atomically on booking |

### ASYNC-01 - Email executor is bounded but not durable

Existing protection:

- Mail execution uses a bounded executor with core 2, max 4, queue 100.

Residual risk:

- Rejection behavior, retry classification, failure persistence, and metrics are
  not explicit.
- `@Async` void failures can be operationally invisible.

Required remediation:

- Use an explicit executor qualifier.
- Record accepted, rejected, success, failure, and latency metrics.
- Retry only transient failures.
- Use an outbox for business-critical messages if delivery guarantees are
  required.

### INFRA-01 and POOL-01 - Deployment and connection budget

Evidence:

- Docker Compose publishes PostgreSQL, Redis, pgAdmin, and MailHog ports.
- Redis has no authentication in the Compose definition.
- Development fallback credentials are weak and pgAdmin/MailHog use floating
  images.
- Docker uses `ddl-auto: update`.
- The Dockerfile runtime/build Java version differs from the Java 21 project
  target.
- Application Hikari maxima are 20 by default, 10 in Docker, and 30 in
  production.
- PostgreSQL local `max_connections` is 100. Three production instances at a
  pool maximum of 30 would reserve up to 90 application connections before
  operational sessions.

Conclusion:

- Compose must be treated as development-only.
- There is no evidence that a larger Hikari pool improves throughput.

Required remediation:

- Remove public infrastructure exposure in production and use secrets.
- Pin image versions.
- Align Java runtime with the build target.
- Budget connections as:
  `(application instances * max pool) + jobs + migrations + operations <
  PostgreSQL safe connection limit`.
- Tune only from Hikari active/pending/timeout and PostgreSQL wait metrics under
  load.

### OBS-01 - Missing performance observability and load scenarios

Evidence:

- Actuator is present.
- No Prometheus registry dependency is present.
- No k6, JMeter, or Gatling scenarios were found.

Required remediation:

- Export HTTP p50/p95/p99, error rate, Hikari active/idle/pending/timeouts,
  external call latency/error, cache hit/miss, rate-limit rejection, job
  duration/failure, JVM heap/GC, and PostgreSQL wait/query metrics.
- Add repeatable load scenarios before claiming improvements.

### Lower-severity maintainability findings

API-04:

- `MentorProfileController` accepts a user-provided sort property and passes it
  to `Sort.by`.
- This is not SQL injection, but invalid properties can produce avoidable server
  errors.
- Replace the free-form field with an allowlisted enum and return a validation
  error for unsupported sorts.

CACHE-02:

- The non-Redis feed cache expires values when they are accessed and does not
  perform a periodic bounded cleanup.
- Unvisited expired keys can remain in memory.
- Replace it with a bounded cache implementation that provides maximum size,
  TTL eviction, and metrics.

FE-05:

- The same wallet balance resource is stored under different React Query keys,
  including `userBalance` and `wallet-balance`.
- This can duplicate reads and cause incomplete invalidation.
- Centralize query-key factories and invalidate one canonical balance key after
  every ledger mutation.

QUALITY-01:

- Frontend lint reports 287 warnings and no errors.
- Missing React hook dependencies can create stale closures; unused code raises
  maintenance and bundle-analysis noise.
- Resolve hook warnings first, then remove unused imports/components in bounded
  batches without mixing the cleanup into performance changes.

## 7. Existing safeguards that should be preserved

- Frontend route-level lazy loading.
- Authentication refresh single-flight behavior.
- React Query focus refetch disabled globally.
- Payment signature and amount verification.
- Gateway transaction and wallet operation uniqueness constraints.
- Stable booking lock order and pessimistic user-row locks.
- Authenticated file upload, multipart size limit, and normalized local paths.
- CSP, frame denial, content-type protection, permissions policy, and referrer
  policy headers.
- Bounded email executor.
- Public feed limit validation.
- Non-root application user in the Docker image.

## 8. Remediation phases

### Phase 2 - Quick wins

Emergency prerequisite:

- Fix SEC-01 before exposing course document preview to untrusted traffic.

Then implement in this order:

1. Central page-size validation and lower FE page sizes.
2. Replace global balance polling with mutation invalidation.
3. Make chat retrieval incremental and pause hidden-tab polling.
4. Debounce and gate mentor search.
5. Remove FE N+1 request fan-out with enriched/batch DTOs.
6. Add dedicated public mentor and review projections/batch queries.
7. Add provider-specific external HTTP timeouts.
8. Isolate tests with Testcontainers and disable seed/runtime DDL in tests.

Required verification:

- API contract tests for page limits.
- React Query request-count tests for affected pages.
- Hibernate query-count tests for mentor/review pages.
- Timeout integration tests using a deliberately slow HTTP stub.
- Re-run the local baseline without claiming production gains.

### Phase 3 - Protection

1. Add differentiated rate limiting.
2. Add persisted idempotency for payment and booking creation.
3. Rotate refresh tokens and detect reuse.
4. Correct callback replay semantics.
5. Add upload/PDF limits and abuse metrics.

### Phase 4 - Performance

1. Establish controlled migrations and schema baseline.
2. Generate representative PostgreSQL data.
3. Capture `EXPLAIN (ANALYZE, BUFFERS)` before and after each query/index change.
4. Activate bounded caches with explicit TTL/invalidation.
5. Split external I/O from database transactions.
6. Add cursor pagination for high-growth histories.

### Phase 5 - Scale

Only after Phase 4 measurements:

1. Batch scheduled jobs and add idempotent claims.
2. Add distributed scheduler locking when running multiple instances.
3. Move shared limiter/cache/session-like state to Redis.
4. Use a shared WebSocket broker if chat runs on multiple instances.
5. Scale the modular monolith horizontally behind a load balancer.

No microservice or Kubernetes migration is justified by current evidence.

### Phase 6 - Verification

Create k6 scenarios for:

- Anonymous job/mentor browsing and search.
- Auth refresh and authenticated header traffic.
- Chat list/history/send.
- Booking contention on the same mentor/time range.
- Deposit create and duplicate idempotency replay.
- Payment callback duplicate/reordered delivery.
- PDF preview limits and slow upstream behavior.
- Scheduled job overlap and restart recovery.

Proposed starting SLOs, to be approved rather than treated as current facts:

- Public read API p95 below 200 ms under agreed target load.
- Internal write API p95 below 300 ms excluding external provider latency.
- Error rate below 1% with zero financial consistency errors.
- Zero Hikari acquisition timeouts and bounded pending threads.
- Zero duplicate booking/payment side effects under replay tests.

## 9. Phase 1 change report

Issues found:

- 1 Critical, 13 High, 12 Medium, and 4 Low findings are documented above.

Files changed:

- This audit report only.

Runtime behavior changed:

- None.

Risks introduced:

- None to application runtime.

Tests performed:

- Backend test suite, frontend production build, frontend lint, local endpoint
  probes, small HTTP benchmark, PostgreSQL schema/index inspection, and static
  code analysis.

Before/after metrics:

- "Before" local baseline is recorded in section 4.
- No "after" result exists because no optimization was implemented in Phase 1.

Not yet handled:

- All remediation items remain pending implementation and verification.

Next action:

- Start Phase 2 with the SEC-01 hotfix and page/request reduction work in small,
  independently tested commits.

## 10. Phase 2 change report

### Issues handled

- Closed SEC-01: course PDF preview no longer accepts arbitrary remote URLs.
  Remote sources require HTTPS, an exact allowlisted host, an allowed
  Cloudinary path, public DNS targets, bounded response size, bounded PDF
  output, bounded page count, and explicit connect/read timeouts.
- Added central API pagination validation. Page numbers cannot be negative and
  page sizes are capped at 100 for authenticated routes and 50 for configured
  public marketplace routes.
- Reduced header, wallet, and chat polling; background-tab polling is disabled.
  Chat history now returns the latest page while preserving chronological UI
  order.
- Added 350 ms debouncing, request cancellation, and minimum query length for
  complaint mentor search.
- Removed frontend request fan-out from My Courses, Mentor Contracts, proposal
  negotiation summaries, and user request negotiation summaries by adding
  bounded summary DTOs and one batch endpoint.
- Removed public mentor-list overmapping and review-page N+1 lookups through
  public DTO mapping, entity graphs, batch loading, and batch target/vote
  resolution.
- Added shared outbound HTTP connect/read timeouts. Deposit exchange-rate and
  payment-create network calls no longer run inside broad database
  transactions.
- Isolated the Spring context test behind a dedicated test profile and
  Testcontainers. Runtime schema repair and seed routines are disabled in
  tests, so a missing Docker runtime skips the context test instead of falling
  back to the development database.

### Main files changed

Backend:

- `common/web/PaginationLimitInterceptor.java`
- `common/config/PaginationProperties.java`
- `common/config/ExternalHttpProperties.java`
- `common/config/RestConfig.java`
- `feature/course/service/impl/CourseDocumentSourceReader.java`
- `feature/course/service/impl/CourseDocumentServiceImpl.java`
- `feature/course/dto/response/CourseEnrollmentCourseSummaryResponse.java`
- `feature/job/dto/response/JobSummaryResponse.java`
- `feature/job/controller/ProposalNegotiationController.java`
- `feature/job/service/impl/ProposalNegotiationServiceImpl.java`
- `feature/user/service/impl/MentorProfileServiceImpl.java`
- `feature/review/service/impl/ReviewServiceImpl.java`
- `feature/wallet/service/impl/DepositOrderPersistenceService.java`
- `src/test/resources/application-test.yml`

Frontend:

- `components/AppHeader.tsx`
- `components/chat/ContextualChatDrawer.tsx`
- `pages/chat/ChatListPage.tsx`
- `pages/mentor/MentorMessagesPage.tsx`
- `pages/user/NewComplaintPage.tsx`
- `pages/user/MyCoursesPage.tsx`
- `pages/mentor/MentorContractsPage.tsx`
- `pages/mentor/MentorProposalsPage.tsx`
- `pages/job/UserRequestDetailPage.tsx`
- `api/mentorApi.ts`
- `api/negotiationApi.ts`

### Before/after

The following values are request-count changes established from the affected
code paths. They are not production throughput claims:

| Flow | Before | After |
|---|---:|---:|
| Authenticated header steady-state polling | about 4 requests/minute/tab | about 1 request/minute/tab |
| My Courses initial data | `1 + N + 2` requests | 3 requests |
| Mentor Contracts dashboard | `3 + uniqueJobs` requests | 3 requests |
| User request latest negotiations | up to 20 requests | 1 batch request |
| Mentor proposal latest negotiations | up to 100 sequential requests | 1 batch request |
| Mentor proposal job details | up to 100 requests | 0 additional requests |
| Complaint mentor search | request per input change/open | debounced 350 ms, old request cancelled |

The local public endpoint latency baseline was not re-labelled as an
improvement because the currently running backend process was not a controlled
fresh deployment of this source state. A comparable load test is deferred to
Phase 6.

### Tests and verification

- Backend compilation passed.
- Full backend suite: 66 tests, 0 failures, 0 errors, 1 skipped.
- The skipped test is the Testcontainers application-context test because
  Docker was unavailable. It did not connect to or mutate the development
  database.
- Added tests for SSRF/path/size rejection, pagination bounds, public mentor
  mapping, review batch mapping, and batch negotiation authorization.
- Frontend TypeScript check passed.
- Frontend production build passed: 2,890 modules in 8.24 seconds.
- Main output remained approximately 404.22 KB raw / 126.76 KB gzip. This
  phase targeted network/database work rather than bundle reduction.
- `git diff --check` passed; only the repository's existing Windows line-ending
  warnings were reported.

### Risks and compatibility notes

- Enrollment, contract, and proposal responses now contain small nested summary
  objects. Existing fields remain present, so the change is additive, but
  consumers should regenerate strict API clients.
- The batch negotiation endpoint accepts at most 100 unique proposal IDs and
  rejects the complete batch if any proposal is missing or inaccessible.
- The latest-negotiation query uses the maximum creation timestamp. If two rows
  have the exact same timestamp, service-side ordering chooses one
  deterministically for the response map; a persisted sequence would be a
  stronger future cursor.
- `MyJobsPage` is capped at the first 100 records but still filters client-side.
  Proper server-side status/search pagination remains required.
- Chat polling was reduced, not replaced by a cursor/WebSocket event model.

### Deliberately not changed

- No database index was added in Phase 2. The local tables are too small for a
  trustworthy plan comparison, and migration/schema drift must be resolved
  before adding measured indexes.
- No cache was activated for correctness-sensitive data.
- No Hikari pool size was increased.
- No retry was added to non-idempotent payment operations.
- No microservice, Kubernetes, Kafka, or RabbitMQ migration was introduced.

### Next action

Phase 3 will add differentiated rate limiting, persisted idempotency for
booking/payment creation, callback replay protection, refresh-token rotation
review, and contention tests. Rate limiting will not replace authorization,
database constraints, or transaction locking.

## 11. Phase 3 change report

### Issues handled

- Added differentiated token-bucket rate limiting for authentication, public
  mentor discovery, recommendations, booking, proposal creation, payment
  creation, file upload, and AI endpoints. Authentication combines IP limits
  with hashed account identifiers where appropriate.
- Added consistent `429 Too Many Requests` responses with `Retry-After` and a
  `mentorx.rate_limit.blocked` Micrometer counter tagged only by policy.
- Added persisted booking idempotency. A replay with the same key and payload
  returns the original appointment without charging escrow again; using the
  key with a different payload is rejected.
- Added persisted payment-create idempotency for VNPay, MoMo, PayOS, and direct
  wallet deposit creation. The raw key is never persisted, and the serialized
  provider initialization response is reused after a successful first call.
- Hardened payment callback replay behavior. Callback signatures and amounts
  are verified, deposit rows are locked for mutation, and valid repeated
  callbacks do not create a second ledger entry.
- Added refresh-token rotation with token families. A valid refresh revokes
  the old token and returns a new token; reuse of a rotated token records the
  event and revokes the complete family.
- Removed logging of even a partially masked VNPay signing secret.

### Rate-limit policies

| Policy | Identity | Limit |
|---|---|---:|
| Login | IP and hashed email | 5/minute each |
| Register | IP | 3/10 minutes |
| Forgot password | IP and hashed email | 3/15 minutes each |
| Send verification | IP and hashed email | 5/10 minutes each |
| Refresh token | IP | 20/10 minutes |
| Mentor search | User, otherwise remote address | 60/minute |
| Public mentor profile | User, otherwise remote address | 120/minute |
| Mentor recommendation | User, otherwise remote address | 20/minute |
| Create appointment | User | 5/minute |
| Read appointment slots | User, otherwise remote address | 60/minute |
| Create proposal | User | 10/minute |
| Create payment | User | 5/10 minutes |
| File upload | User | 10/10 minutes |
| AI chat | User | 20/minute |
| AI explanation | User | 30/minute |

Payment callback, return, and webhook routes are intentionally not included in
the payment-create policy. They rely on provider authentication, amount
verification, row locks, transaction uniqueness, and idempotent state
transitions.

### Main files changed

- `common/config/RateLimitProperties.java`
- `common/security/RateLimitGuard.java`
- `common/web/RateLimitInterceptor.java`
- `common/exception/GlobalExceptionHandler.java`
- `common/util/IdempotencyKeyUtil.java`
- `auth/entity/RefreshToken.java`
- `auth/repository/RefreshTokenRepository.java`
- `auth/service/serviceImpl/AuthServiceImpl.java`
- `feature/appointment/service/AppointmentService.java`
- `feature/payment/service/impl/VNPayServiceImpl.java`
- `feature/payment/service/impl/MomoServiceImpl.java`
- `feature/payment/service/impl/PayOSServiceImpl.java`
- `feature/wallet/service/impl/DepositOrderPersistenceService.java`
- `db/migration/V2.25.0__booking_and_payment_idempotency.sql`
- Frontend payment, appointment API, and booking modal submit paths.

### Before/after

| Risk | Before | After |
|---|---|---|
| Repeated booking submit | Could charge and create twice | Same logical request replays the persisted result |
| Concurrent overlapping booking | Application checks only were at risk | Stable participant locks plus overlap check and persisted request key |
| Repeated payment-create | New local/provider order per attempt | One deposit order and reusable provider response per key |
| Repeated provider callback | Inconsistent conflict/error behavior | Locked, amount-verified, idempotent transition |
| Refresh token theft/replay | Same refresh token remained valid until expiry/logout | Single-use rotation and family revocation on reuse |
| Endpoint abuse | Login-attempt service only; no grouped API limiter | Endpoint-specific token buckets and `429` response |

These are behavior and consistency results from tests and code paths, not
throughput claims.

### Tests and verification

- Backend compilation passed.
- Full backend suite: 75 tests, 0 failures, 0 errors, 1 skipped.
- The skipped Testcontainers context test did not fall back to the development
  database; Docker was unavailable.
- Added tests for bucket exhaustion and metrics, `429` response headers,
  booking replay/mismatched payload, deposit replay/mismatched payload, refresh
  rotation, and refresh-token reuse.
- Frontend TypeScript check passed.

### Risks and remaining work

- Buckets are held in bounded Caffeine memory. This is correct for one backend
  instance but is not a distributed limit; Phase 5 must use Redis-backed state
  before enabling multiple production instances.
- The client reuses an idempotency key for in-memory retries. A browser restart
  can lose a pending key; server-side uniqueness still protects requests that
  carry the original key.
- Two concurrent payment initialization attempts can reach a provider with the
  same gateway order ID before the first provider response is persisted.
  Providers must treat that order ID idempotently; a persisted initialization
  lease/state machine is the next hardening step if provider behavior or load
  testing shows it is needed.
- Strict refresh-token family revocation protects against replay but can log a
  user out across tabs when two tabs refresh the same token concurrently.
  Cross-tab client coordination or a tightly bounded grace design should be
  evaluated before changing this security tradeoff.
- The migration must be applied by the deployment pipeline before production
  rollout. Hibernate schema update is not a production migration strategy.

### Next action

Phase 4 will activate narrowly scoped Caffeine caches with explicit TTL and
invalidation, move non-critical post-commit work to bounded executors where
safe, reduce production logging, review Hikari settings, and add only
query-driven database indexes.
