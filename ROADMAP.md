# DUO Roadmap

Current version: **0.7.0 release candidate** (not release-ready; see [release audit](docs/RELEASE_AUDIT_2026-12-06.md)).

## Status summary

| Area | Status |
|---|---|
| Local encrypted preferences | Done |
| Supabase Auth + pairing | Implemented; staging E2E pending |
| Shared chat, memories, tasks, shopping, mood, wishes | Implemented; two-device E2E pending |
| Calendar + budget | Implemented; two-device E2E pending |
| Private photo upload/download | Implemented; runtime Storage isolation pending |
| Cloud ZIP export | Implemented; volume/missing-media tests pending |
| Account deletion + partner retention | DB migrations and SQL fixture test done; Edge Function deployment/E2E pending |
| Room + SQLCipher outbox | Implemented for supported JSON writes |
| WorkManager retries | Implemented; device validation pending |
| Offline photo upload | Implemented; device validation pending |
| Offline delete/cache/conflict handling | Not implemented |
| Realtime / push | Not implemented |
| Public legal pages | Drafts ready; operator/legal fields and Pages deployment pending |
| Signed APK/AAB | Workflow ready; signing secrets and release run pending |
| Two-device physical QA | Not started |

---

## 0.7.0 — Hardening and release candidate

### Completed in code / connected backend
- [x] Split major Compose screens into modules.
- [x] API 36 compile/target configuration and Android 16 edge-to-edge handling.
- [x] Input validation for invite codes, amounts, dates and DST gaps/overlaps with unit tests.
- [x] Supabase schema/RLS hardening and private Storage policies.
- [x] Apply migrations 0001–0013 to the connected Supabase project.
- [x] Read-only backend verification for RLS, grants, RPCs and private Storage.
- [x] Transaction-wrapped SQL fixture test for partner-preserving and final-member account deletion (rolled back).
- [x] Cloud ZIP export for pair records and private memory photos.
- [x] In-app cloud-account deletion controls and retry-safe Edge Function source.
- [x] SQLCipher Room outbox and WorkManager retry for JSON inserts and completion RPCs.
- [x] Resume pending outbox work after process restart; block sign-out/deletion while writes remain.
- [x] Draft privacy policy, external deletion page, Data Safety worksheet and release runbook.
- [x] CI unit tests and debug APK build; Deno type-check for deletion function.

### Must close before public release
- [ ] Confirm the connected Supabase project is the intended staging environment.
- [ ] Deploy the deletion Edge Function to staging and test Auth + Storage cleanup retries, including simultaneous deletion.
- [ ] Test RLS and private Storage with two paired accounts and a third unrelated account.
- [ ] Validate invite expiry, reuse, concurrent acceptance and full-pair rejection.
- [ ] Test cloud export with large data, missing photos and complete ZIP integrity.
- [x] Add encrypted offline photo upload queue with idempotent Storage upsert.
- [ ] Add delete operations, cached reads and simultaneous-edit conflict resolution before claiming full offline sync.
- [ ] Add repository, auth/pairing, migration and Compose UI tests.
- [ ] Complete legal operator/contact, age group, retention, subprocessors and processing-time fields.
- [ ] Publish public privacy/deletion pages and verify HTTPS.
- [ ] Configure release signing secrets and produce a signed APK/AAB.
- [ ] Complete physical two-device QA and third-account isolation tests.
- [ ] Complete Play Console Data Safety, deletion, store listing and testing track declarations.

## 1.0.0 — Production readiness

- [ ] Full offline-first data model with media queue and conflict resolution.
- [ ] Realtime updates and/or documented refresh strategy.
- [ ] Production QA on multiple real devices and Android versions.
- [ ] Signed AAB published through Play App Signing.
- [ ] Rate limits and abuse protection for invite and deletion flows.
- [ ] Monitoring, crash reporting and operational incident procedures.
- [ ] Store listing assets and staged rollout.

