# Architecture Map

## Product Model

Mentor X is a marketplace and operational workspace connecting learners or
clients with mentors. A user is always a `USER`; approved mentor capability is
an additive role and mode. The main business surfaces are:

- Public discovery: mentors, jobs, courses, users, and blog content.
- Client workspace: jobs, proposals, contracts, wallet, learning, complaints,
  reviews, and chat.
- Mentor workspace: proposals, contracts, schedule, courses, earnings, reviews,
  and messages.
- Internal operations: mentor approval, moderation, disputes, complaints,
  finance, content, and platform settings.

## Backend

### Runtime

- Java 21, Spring Boot 3.2.5, Spring Security, Spring Data JPA.
- PostgreSQL is the source of truth; Redis is present for cache/runtime support.
- JWT bearer access tokens plus an HttpOnly refresh-token cookie.
- WebSocket/STOMP for real-time communication.
- Flyway migrations under `src/main/resources/db/migration`.
- Modular monolith organized under `com.mentorx.api.feature`.

### Layers

Each feature generally follows:

`controller -> service interface -> service implementation -> repository -> entity`

DTOs and mappers isolate API contracts from persistence. Cross-cutting code is
under `common`, including security, configuration, exceptions, enums,
sanitization, and response envelopes.

`appointment` currently departs from this convention: `AppointmentService` is a
large concrete service rather than an interface plus implementation.

### Feature Inventory

| Feature | Main responsibility | Audit note |
| --- | --- | --- |
| `auth`, `user` | identity, onboarding, roles, verification, bank accounts | Core identity source |
| `mentor` | packages, availability, offerings, profile assets | Feeds booking flow |
| `job` | jobs, proposals, negotiations, contracts, milestones | Highest authorization risk |
| `wallet`, `payment` | ledger, escrow, deposits, withdrawal, gateways | Financial critical path |
| `appointment` | paid mentor sessions and scheduling | Concurrency gap |
| `course` | catalog, curriculum, purchase, access, progress, quiz, Q&A | Access protected in service |
| `chat` | rooms, membership, messages, blocking, WebSocket | Requires dedicated follow-up tests |
| `review` | reviews, votes, reports | Requires dedicated follow-up tests |
| `complaint`, `moderation` | complaints, evidence, reports, disputes | Moderator and admin separation |
| `notification` | user notifications and admin sends | Ownership checks verified |
| `analytics`, `feed`, `matching` | events, recommendations, snapshots | Canonical profile-ranking v1; request/vector retrieval remains |
| `system`, `blog`, `ai` | settings, taxonomy, files, content, AI proxy | FE uses the authenticated BE AI proxy |

The source tree contains about 710 Java files and 19 test files. Most
business-critical features currently have no focused tests.

## Frontend

### Runtime

- React 18, TypeScript, Vite 7, React Router 6.
- React Query 3 for server state and Zustand for client/auth state.
- React Hook Form and Zod for forms.
- Axios API client with bearer-token refresh behavior.
- Tailwind CSS and local components for UI.

### Layers

| Path | Responsibility |
| --- | --- |
| `src/pages` | route-level product screens |
| `src/components` | shared and feature UI |
| `src/api` | HTTP contracts and endpoint adapters |
| `src/services` | cross-feature services, including the current AI client |
| `src/store` | auth and client-side state |
| `src/types` | shared API and domain types |
| `src/hooks` | reusable behavior and integrations |

`src/api/client.ts` currently performs global heuristic response normalization.
That behavior crosses domain boundaries and can hide API contract errors.

### Active Routing

`src/main.tsx` loads `src/App.tsx`. The active router contains:

- Public main layout: home, mentors, users, jobs, courses, about, and blog.
- Protected client routes: job management, wallet, payment returns, and chat.
- Profile workspace: account, jobs, learning, wallet, complaints, and reviews.
- Mentor workspace: proposals, contracts, schedule, courses, earnings, reviews,
  and messages.
- Admin workspace: users, mentor applications, jobs, courses, complaints,
  disputes, wallet, support, reports, and settings.
- Course learning routes are not wrapped by the frontend `ProtectedRoute`; the
  backend service still enforces lesson access.
- The AI assistant widget is mounted globally.

`src/App.jsx` and `src/main.jsx` are stale, inactive entrypoint artifacts.

### UI Direction

Mentor X should be a trustworthy, practical, moderately dense marketplace and
workspace. Operational pages should prioritize state, ownership, next actions,
and evidence over decorative dashboard cards. Public pages can be more
expressive, but must use real product data and preserve trust.

The frontend has a valid `PRODUCT.md` but no `DESIGN.md`. A design contract
covering type, spacing, color, density, motion, content, accessibility, and
responsive behavior is required before broad visual refactoring.

## Cross-Repository Contract

The backend owns:

- State-transition legality.
- Authorization and ownership.
- Money movement and idempotency.
- Canonical DTO meanings and validation.

The frontend owns:

- Honest presentation of backend state.
- Route guards and user guidance as usability controls, not security controls.
- Typed request and response adapters without silent contract guessing.
- Loading, empty, error, locked, and permission-denied states.

The API contract is currently not generated or schema-checked between
repositories. DTO drift is therefore detected late and is visible in the
negotiation flow.
