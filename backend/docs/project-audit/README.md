# Mentor X Project Audit

Last reviewed: 2026-07-26

This directory is the persistent engineering memory for the Mentor X backend and
frontend. It records verified architecture, business flows, audit findings, and
the remediation sequence. It is an audit baseline, not a replacement for the
feature rules under `docs/rules`.

## Repositories

| Area | Repository | Reviewed branch | Reviewed commit |
| --- | --- | --- | --- |
| Backend | `mentorx-be` | `feature/review-appointment-api` | `f44afb7` |
| Frontend | `mentorx-fe` | `feature/ui-fixes` | `36c2b3b` |

Both branches were up to date with their configured upstream when this audit
started.

## Documents

- `AI_CONTEXT.md`: token-efficient task router and active risk index. Read this
  first.
- `ARCHITECTURE.md`: repository structure, runtime boundaries, and ownership.
- `FLOW_REGISTRY.md`: verified end-to-end product and money flows.
- `FINDINGS.md`: evidence-backed security, logic, UI, and quality findings.
- `REMEDIATION_ROADMAP.md`: ordered repair waves and acceptance criteria.
- `VERIFICATION_BASELINE.md`: commands, results, dependency audit, and gaps.

## Operating Rules

1. Product rules in `docs/rules` remain authoritative.
2. Actor identity must come from the authenticated security context. Request
   IDs are references only and must be matched against the authenticated actor.
3. Ownership checks belong in the service layer even when controller or route
   security also exists.
4. Money and state transitions require transaction boundaries, row locking or
   database constraints, idempotency, and concurrency tests.
5. No production UI may silently use fake data. Demo-only routes must be
   unavailable in production builds.
6. Do not close a finding until an automated regression test proves the
   intended authorization or business invariant.
7. Update this audit when a flow, endpoint contract, role rule, or financial
   transition changes.

## Audit Status

This is the first deep static and baseline runtime audit. No product logic was
changed during this pass. The highest-risk areas are ready for implementation,
but additional endpoint-by-endpoint authorization tests are still required as
part of remediation.
