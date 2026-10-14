# Report Outline — Scaler Neovarsity / Woolf, Applied Software Project Report (Backend)

## Formatting rules (from template)
- ≥ 40 pages. Margins: 1.25" left/right, 1" top/bottom.
- Times New Roman; headings 14pt bold, body 12pt, all black.
- Body 1.5 line spacing; lists of tables/figures/references single-spaced.
- Title page & chapter titles centered; subheadings left; body justified.
- Captions on every table/figure; numbering per chapter (Table 2.02 = 2nd table in ch. 2).

## Front matter
- Title page: name, submission month, Scaler mentee email, supervisor (Naman Bhalla), date
- Certification (supervisor), Declaration of original work **incl. AI tool disclosure** (← docs/ai-usage-log.md)
- Acknowledgment, List of Tables, List of Figures, Table of Contents

## Chapters → source in repo
| # | Chapter | Target pages | Source |
|---|---|---|---|
| — | Abstract (< 300 words) | 1 | everything |
| 1 | Project Description: objectives, relevance, diagrams | 3–4 | docs/prd-scoped.md |
| 2 | Requirement Gathering: FR/NFR, users, use cases + use-case diagram, feature tables | 5–6 | docs/prd-scoped.md |
| 3 | Class Diagrams (LLD) | 5–6 | docs/services/*.md (Mermaid class diagrams) |
| 4 | Database Schema Design: tables, PK/FK, cardinality, ER diagram | 5–6 | Flyway migrations, docs/services/*.md |
| 5 | Feature Development Process: one feature's request flow, implementation, before/after benchmarks | 5–6 | product-service caching, benchmarks/ |
| 6 | Deployment Flow: AWS EC2, VPC, SGs, RDS, cache, Beanstalk/managed | 5–6 | docs/deployment.md + AWS screenshots |
| 7 | Technologies Used: description, real-world use, examples | 4–5 | docs/adr/, pom.xml |
| 8 | Conclusion: takeaways, applications, limitations + cost, improvements | 2–3 | ADRs, stretch items |
| 9 | References | 1–2 | — |

> Note: the template numbers Abstract as chapter 1; adjust numbering to match the template exactly when formatting.
