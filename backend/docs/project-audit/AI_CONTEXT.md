# AI Context Router

Purpose: help an AI agent load the minimum correct context for a task without
reading every project document.

## One-Minute Startup

From workspace root:

1. Read the target repository `AGENTS.md`.
2. Check `git status`, current branch, and recent relevant changes.
3. Select one task row from the matrix below.
4. Read only the listed rules and named audit sections.
5. Search current code, tests, and migrations for the exact symbols involved.
6. Expand context only when evidence crosses another domain.

Do not read all of `ARCHITECTURE.md`, `FLOW_REGISTRY.md`, and `FINDINGS.md` by
default. Locate sections first:

```powershell
rg -n "^## |^### " docs/project-audit
rg -n "^### SEC-002|^### LOG-001" docs/project-audit/FINDINGS.md
```

## Source Precedence

1. `docs/rules`: intended product and engineering behavior.
2. Current code, migrations, and tests: implemented behavior.
3. `FLOW_REGISTRY.md`: reviewed end-to-end interpretation.
4. `FINDINGS.md`: known gaps with evidence.
5. `REMEDIATION_ROADMAP.md`: proposed order, not product truth.

If rules and code differ, report the difference. Do not silently make the audit
or roadmap authoritative over a product rule.

## Task Reading Matrix

Paths are relative to the named repository.

| Task domain | Minimum backend rules | Minimum frontend rules | Audit sections |
| --- | --- | --- | --- |
| Auth, identity, roles | `00`, `01`, `03`, `10`, `13` | `00`, `01`, `06`, `12` | Architecture: Product Model; Flow: Identity; `SEC-005` |
| Job and proposal | `00`, `02`, `03`, `06`, `13` | `00`, `02`, `06`, `07`, `12` | Flow: Job/Proposal; `SEC-002`, `LOG-002` |
| Negotiation | `02`, `03`, `05`, `06`, `13` | `02`, `06`, `07`, `12` | Flow: Job/Proposal; `SEC-002`, `LOG-002` |
| Contract and escrow | `02`, `03`, `04`, `05`, `09`, `13` | `02`, `06`, `07`, `12` | Flow: Job/Proposal; `SEC-003`, `LOG-002` |
| Wallet, payment, withdrawal | `02`, `03`, `04`, `09`, `10`, `13` | `02`, `06`, `12` | Flow: Wallet; verified protections |
| Appointment | `02`, `03`, `04`, `09`, `13` | `02`, `06`, `12` | Flow: Appointment; `LOG-001` |
| Mentor discovery/recommendation | `00`, `01`, `03`, `11`, `12`, `13` | `00`, `04`, `05`, `06`, `10`, `12` | Flow: Mentor Discovery; `LOG-004` |
| Course access and learning | `00`, `01`, `02`, `03`, `13` | `00`, `02`, `05`, `06`, `10`, `12` | Flow: Course; `LOG-003` |
| Chat and realtime | `01`, `03`, `10`, `13` | `01`, `06`, `10`, `12` | Flow: Chat; test gap in `QUAL-002` |
| Complaint, review, moderation | `01`, `02`, `03`, `04`, `13` | `01`, `02`, `06`, `12` | Flow: Complaint/Report; `QUAL-002` |
| Notification | `01`, `03`, `13` | `01`, `06`, `12` | Flow: Notifications; verified protections |
| Frontend UI/UX | Product rule matching the feature | `00`, `04`, `05`, `09`, `10`, `12` | Architecture: UI Direction; `UX-001`, `UX-002` |
| Frontend API/types | API rule matching the feature | `03`, `05`, `06`, `12` | `ARCH-001`; related flow section |
| AI assistant | `03`, `10`, `13` | `06`, `09`, `12` | `SEC-001` |
| Build, tests, dependencies | `12`, plus touched feature rule | `11`, plus touched feature rule | `QUAL-001`, `QUAL-002`, `SEC-004`, `OPS-001`, baseline |
| Runtime performance | `07`, `09`, `12`, `13` | `03`, `06`, `10`, `11`, `12` | `mentorx-fe/docs/PERFORMANCE_AUDIT.md`; exact endpoint/query path |
| Cleanup or migration | `09`, `14`, plus touched feature rules | `09`, `13`, plus touched feature rules | `ARCH-002`; relevant roadmap wave |

Rule numbers refer to each repository's `docs/rules` filenames. Read
`docs/rules/README.md` only when the number-to-file mapping is not already
known.

## Active Risk Index

Read the named finding, not the whole findings file:

| ID | Scope | Priority |
| --- | --- | --- |
| `SEC-001` | Provider key rotation pending; code exposure fixed | P0 |
| `LOG-001` | Appointment DB concurrency proof/constraint hardening | P2 |
| `LOG-002` | Negotiation contract drift | P1 |
| `SEC-004` | React Query/Router major dependency migrations | P1 |
| `ARCH-001` | Heuristic frontend API normalization | P1 |
| `QUAL-002` | Missing critical-flow tests | P1 |

Lower-priority UI, performance, dead-code, and test-environment findings remain
indexed by heading in `FINDINGS.md`.

## Search Before Reading

Prefer symbol and endpoint searches over directory-wide reading:

```powershell
rg -n "methodName|EndpointPath|DTOName" src
rg -n "@PreAuthorize|requestMatchers|require.*Access" src/main/java
rg -n "FindingId|Flow heading" docs/project-audit
rg --files src | rg "FeatureName|EntityName"
```

For a business mutation, inspect in this order:

1. Controller and request DTO.
2. Service implementation and authorization helper.
3. Repository locking/query behavior.
4. Entity state transition.
5. Migration constraints and indexes.
6. Existing tests.
7. Frontend API adapter and all callers when the contract changes.

## Context Expansion Rules

Expand beyond the selected row only when:

- A state transition moves money or escrow.
- Actor identity or role boundaries change.
- A DTO is consumed by the other repository.
- A migration changes uniqueness, locking, or compatibility.
- Current code contradicts the selected product rule.

Do not reload documents already summarized in the current task. Keep exact
finding IDs, method names, and file paths in working notes instead.

## Updating This Audit

When fixing a finding:

1. Keep its ID stable.
2. Add regression-test evidence.
3. Move it from open to verified only after tests pass.
4. Update `FLOW_REGISTRY.md` if flow status changes.
5. Update `VERIFICATION_BASELINE.md` when tooling or dependency status changes.
