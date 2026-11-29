# MentorX

MentorX is a mentor marketplace platform that connects learners with mentors for discovery, job-based support, proposal negotiation, contract delivery, payments, messaging, and administration. This repository contains both the backend API and the frontend web application.

## Repository structure

```text
MentorX/
  backend/    Spring Boot API, business logic, integrations, and infrastructure config
  frontend/   React + TypeScript web client for public, user, mentor, and admin experiences
  README.md
```

## Branches

| Branch | Purpose | Contents |
| --- | --- | --- |
| `main` | Combined repository view | `backend/`, `frontend/`, and this README |
| `Backend` | Backend-focused branch | Backend source at repository root |
| `Frontend` | Frontend-focused branch | Frontend source at repository root |

## Backend

The backend lives in [`backend/`](./backend) and provides the core product APIs and domain workflows.

### Highlights

- Modular Spring Boot monolith organized by business domains
- Authentication with JWT and OAuth2 client integration
- Mentor discovery, job posting, proposals, and contract lifecycle management
- Wallet, deposit, escrow, release, refund, and withdrawal flows
- Chat, notifications, reviews, verification, and moderation features
- PostgreSQL, Redis, WebSocket, mail, and external payment/media integrations

### Tech stack

- Java 21
- Spring Boot 3.2.5
- Spring Security, Spring Data JPA
- PostgreSQL, Redis
- Maven
- Docker Compose

### Run locally

```bash
cd backend
cp .env.example .env
docker-compose up -d postgres redis
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
./mvnw spring-boot:run
```

Default local endpoints:

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI: `http://localhost:8080/api-docs`

For backend-specific details, see [`backend/README.md`](./backend/README.md).

## Frontend

The frontend lives in [`frontend/`](./frontend) and delivers the MentorX web experience across multiple product surfaces.

### Highlights

- Public marketplace for mentors, jobs, and courses
- User workspace for jobs, proposals, wallet, purchases, and profile settings
- MentorHub for mentor profile, proposals, contracts, courses, schedule, earnings, and messaging
- AdminHub for moderation, verification, support, reports, and operations
- Typed API integration with React Query and Zustand-based client state

### Tech stack

- React 18
- TypeScript
- Vite
- React Router
- React Query, Zustand
- React Hook Form, Zod
- Tailwind CSS

### Run locally

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Default local URL:

- App: `http://localhost:3000`

The Vite dev server proxies `/api` and `/uploads` to `http://localhost:8080` by default.

For frontend-specific details, see [`frontend/README.md`](./frontend/README.md).

## Local development notes

- Start backend services and API before using frontend flows that depend on live data.
- Keep real secrets out of git. Use `.env.example` files as templates.
- The backend supports Docker-based local infrastructure through `backend/docker-compose.yml`.
- The frontend expects `VITE_API_BASE_URL=/api` for local development unless you intentionally configure a direct backend URL and matching CSP/connect settings.

## Documentation

- Backend guide: [`backend/README.md`](./backend/README.md)
- Frontend guide: [`frontend/README.md`](./frontend/README.md)
- Backend docs: [`backend/docs/`](./backend/docs)
- Frontend docs: [`frontend/docs/`](./frontend/docs)
