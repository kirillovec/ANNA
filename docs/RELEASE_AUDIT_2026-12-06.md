# Release readiness audit — 2026-12-06

Scope: release-candidate code, connected Supabase schema checks, and CI evidence. This document distinguishes automated checks from tests that require a deployed Edge Function, configured legal services, Play Console access, or physical devices.

## Verified

- Android CI on commit `1cd4a7a` completed successfully: unit tests, API 36 debug APK build, APK existence verification, and artifact upload all passed. Artifact `DUO-debug-apk` ID `15986915361` was downloaded and ZIP/APK integrity verified. Later queue-hardening and migration-0013 changes still require their own CI run before being treated as validated.
- Supabase Edge Function CI completed successfully with `deno check` on the updated deletion function.
- Pure input-validation unit tests cover invite-code format, amount parsing/rounding/overflow, strict calendar dates, and Stockholm daylight-saving gaps/overlaps.
- Local preferences use AndroidX EncryptedSharedPreferences backed by Android Keystore. The Room outbox uses SQLCipher and WorkManager.
- The connected Supabase project is active in region `eu-west-2` (London, UK). Migrations `0001`–`0013` have been applied. Android CI embeds only the public project URL and publishable key; no service-role key or JWT secret was found in the candidate DEX. All 12 app tables have RLS enabled; the app tables currently contain zero rows.
- `supabase/verification/verify_backend.sql` passed after migration `0013`. It checks RLS, table and column privileges, RPC grants, private Storage bucket policies, and the service-role-only durable cleanup queue, including owner-scoped Storage UPDATE for photo upserts.
- Supabase security advisor reports no critical findings. It reports one informational finding for the cleanup queue having RLS enabled with no client policies (intentional deny-by-default; service_role has explicit table grants and bypasses RLS) and three warnings for authenticated access to the intentional security-definer pairing RPCs (`duo_is_member`, `duo_create_pair_invite`, `duo_accept_pair_invite`). Their grants and caller checks are covered by the SQL verifier.
- A transaction-wrapped SQL fixture test passed for both deletion cases: one member leaves and shared records are retained/anonymized with the remaining member promoted to owner; final member leaves and pair records are deleted while a durable Storage-cleanup task is created. The fixture transaction was rolled back; no persistent test users or app records were created.
- The SQL test initially exposed two PL/pgSQL name-resolution errors. Migrations `0011` and `0012` corrected them, and the fixture test then passed.
- The deletion Edge Function now processes durable Storage-cleanup tasks after the database transaction, so a failed Storage deletion can be retried without losing the cleanup marker. It has **not** been deployed to the connected project.
- Cloud export is a streamed ZIP containing account/pair metadata, all pair-scoped content tables, and private memory photos. Photo downloads are capped at 25 MiB each and 500 MiB total. Production-like export tests remain open.
- Room/WorkManager retries supported JSON/PostgREST inserts, idempotent completion RPCs, and private photo uploads stored as SQLCipher-encrypted BLOBs and replayed with Storage upsert semantics. The app resumes the queue after process restart and blocks sign-out/cloud-account deletion while queued changes remain. Deletion of existing records, cached offline reads, and simultaneous-edit conflict resolution are not implemented.
- The signed-release workflow exists and verifies signed APK/AAB outputs, but no signed AAB has been produced.

## Remaining release blockers

### P0 — account and data lifecycle
- [x] Database migrations `0001`–`0012` applied to the connected Supabase project.
- [x] Backend schema/RLS/privilege verification passed.
- [x] Transaction-wrapped deletion fixture test passed and rolled back.
- [ ] Confirm the connected Supabase project is the intended staging environment before deploying destructive Edge Function behavior.
- [ ] Deploy and test `delete-account` Edge Function, including Auth deletion and retryable private Storage cleanup.
- [ ] Run end-to-end deletion tests with two real staging accounts, including simultaneous deletion and Storage/Auth failure retries.
- [ ] Configure Supabase Auth email OTP/SMTP and redirect URLs for the public deletion page.

### P0 — backend security and integration
- [ ] Test RLS and private Storage access with two paired accounts and a third unrelated account.
- [ ] Test invite expiration, reuse, concurrent acceptance, full-pair rejection, and one-pair-per-user constraints.
- [ ] Verify Auth email confirmation, SMTP, redirect URLs, project quotas, backups, logs, and secret handling.
- [ ] Validate that all private photos are reachable by pair members only and cannot be fetched by unrelated accounts.

### P1 — data reliability and product quality
- [x] SQLCipher Room outbox and WorkManager retries for supported JSON writes/completion RPCs.
- [x] Resume pending outbox work after process restart.
- [x] Prevent sign-out and cloud-account deletion while unsynced operations remain.
- [x] Add encrypted offline photo-upload queue with idempotent Storage upsert.
- [ ] Add delete queues, cached offline reads, and a defined simultaneous-edit conflict policy.
- [ ] Add repository, auth/pairing, migration, and Compose UI tests.
- [ ] Verify cold start, token rotation, airplane mode, process death, low storage, and two-device convergence.

### P1 — Google Play and release operations
- [ ] Confirm required GitHub Actions release secrets and run the signed APK/AAB workflow.
- [ ] Verify the release AAB signature and inspect the minified release build.
- [ ] Complete legal developer name, contact email, postal address/country, effective date, age group, retention/backup periods, subprocessors, and request-processing timelines.
- [ ] Publish the two legal pages from `main` through GitHub Pages and verify both public HTTPS URLs. The workflow intentionally refuses to publish incomplete templates.
- [ ] Complete Play Console Data Safety, account/data deletion declarations, store listing, content rating, target audience, and testing tracks.
- [ ] Complete physical QA on at least two Android devices, including edge-to-edge behavior on Android 15/16.

## Current release decision

**Not release-ready.** Backend schema checks and a rollback-only SQL deletion fixture passed, and the Android/Edge Function CI passed on commit `0942a41`. The latest branch head still needs fresh CI. The Edge Function is not deployed; the connected project has not been confirmed as staging; public legal pages are not published; signing secrets/AAB are unverified; and real two-device QA has not been performed.

No production account or app content was modified during the SQL fixture test.
