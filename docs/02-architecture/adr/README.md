# Architecture Decision Records (ADRs)

This directory records key architectural decisions made for **AEXTube**, including the context, alternatives evaluated, and long-term trade-offs.

---

## ADR Index

| ID | Title | Status | Date |
| :--- | :--- | :--- | :--- |
| [ADR-0001](./0001-tech-stack-compose-tv-media3.md) | Tech Stack: Native Kotlin, Jetpack Compose for TV, and Media3 + FFmpeg | Accepted | 2026-12-14 |
| [ADR-0002](./0002-api-free-ingestion-and-lan-qr-upload.md) | API-Free Playlist Ingestion and Embedded LAN QR Upload | Accepted | 2026-12-14 |

---

## ADR Template

When adding a new ADR, copy the template below into `NNNN-short-kebab-title.md` and add a row to the index table above.

```markdown
# ADR-NNNN: Title

- **Status**: Proposed | Accepted | Deprecated | Superseded by ADR-XXXX
- **Date**: YYYY-MM-DD

## Context
What is the problem or technical force motivating this decision?

## Decision
What is the chosen approach?

## Alternatives Considered
1. **Alternative A**: Pros / Cons
2. **Alternative B**: Pros / Cons

## Consequences
- **Positive**: ...
- **Negative / Trade-offs**: ...
```
