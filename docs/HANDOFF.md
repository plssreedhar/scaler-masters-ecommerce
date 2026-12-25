# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-12-25) — report FINAL (checked against WOOLF template), ready to submit (deadline 2026-12-31)
- Code: all 6 services green (143 tests, recounted with `mvn clean verify` 2026-12-25). **Deployed to AWS 2026-12-25** (EC2 t3.large + RDS MySQL 8.4, ap-south-1):
  deploy.sh + smoke test passed on the host and from the laptop over the internet. Evidence: `docs/aws-evidence.md`,
  screenshots in `report/screenshots/`. **Torn down** and verified: no EC2/RDS/EBS/EIP/SG/snapshot left.
  AWS Budget `ecom-demo-6usd` ($6/month, email alerts) still exists — harmless, delete any time.
- **Report final:** `report/Applied_Software_Project_Report.docx` + `.pdf`, 80 pages. Section 7.6 has real evidence;
  name "Sreedhar Punnamaraju", submission date 25/12/2026, signature on Declaration. Supervisor signature line
  (Certification page) intentionally blank.
- Report build now runs on Windows: extract `report/report-source.tgz`, `npm i docx@9`, `pip install pypdf pillow`,
  put `sig.png` (not in repo) next to build.js, `bash make-win.sh` (LibreOffice; Word automation hangs on PDF export).

## Next
1. User: read the final PDF once, then submit on the portal.
2. Optional: revoke the GitHub fine-grained token used on EC2; delete the AWS budget; local Docker run needs host
   port 3306 freed (local MySQL) — not required for submission.

## Log
- 2026-12-25 · Claude Code: independent review fixes — test total corrected to 143, public-repo wording, diagrams re-rendered, citations; 80 pages.
- 2026-12-25 · Claude Code: report checked against the WOOLF template (Certification / Declaration verbatim, signature layout, heading/caption sizes).
- 2026-12-25 · Claude Code: AWS deploy + screenshots + teardown; report Section 7.6, name/dates/signature; 75-page final build.
- 2026-12-24 · Claude Code: started local full-stack run; images built, blocked on port 3306 conflict; AWS CLI/jq missing. Paused by user.
- 2026-11-24 · Cowork: wrote full report (74 pp) from docs/ + benchmark; diagrams rendered; saved under report/.
- 2026-10-29 · Cowork: wrote Day 7 Docker + AWS scripts + smoke test + deployment guide.
- 2026-10-28 · Claude Code: all 6 modules green; pushed. (Logged as 185/185 — actual count is 143, corrected 2026-12-25.)
- 2026-10-28 · Cowork: wrote Day 6 payment, notification, gateway.
- 2026-10-27 · Claude Code / Cowork: Day 5 order-service (43/43).
- 2026-10-26 · Claude Code / Cowork: Day 4 product-service (28 tests; "70/70" was the user+product total at the time), k6 benchmark.
- 2026-10-25 · Claude Code / Cowork: Day 3 user-service (46/46); re-plan; Docker IT fix.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service.
