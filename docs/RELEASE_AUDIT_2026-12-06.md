# Release readiness audit — 2026-12-06

Scope: static repository review of the current release-hardening branch. This document distinguishes code/configuration evidence from checks that require a live Supabase project, Play Console access, or physical devices.

## Verified in repository

- Android CI on commit `d4676db2ec240cbacc92be1fe250518b8c31efcf` completed successfully: unit tests, debug APK build, APK existence check, and artifact upload all passed.
- Pure input validation has unit tests for invite-code format, amount parsing/rounding/overflow, strict calendar dates, and Stockholm daylight-saving gaps/overlaps.
- Local preferences use AndroidX EncryptedSharedPreferences backed by Android Keystore. Legacy plaintext preferences are cleared only after encrypted migration commits successfully.
- Supabase migrations `0001`–`0009` define pair membership, one-time hashed invitations, pair-scoped RLS, private media storage, restricted update grants, and privacy-preserving account deletion.
- On 2026-12-06 the connected Supabase project reported migrations `0001`–`0009` applied; all 12 app tables had RLS enabled and zero rows. The repository verification SQL passed, and a read-only privilege check confirmed the deletion-preparation RPC is executable by `service_role` only. The deletion Edge Function is not deployed.
- The backend verification SQL checks schema objects, RLS enabled flags, RPC/table privileges, private bucket existence, and protected column grants. It is a schema/privilege smoke check, not an end-to-end RLS penetration test.
- Cloud export now downloads all pair-scoped content tables and private memory photos into a JSON archive (photo payloads are base64, 100 MiB total photo cap). It is implemented in the client but requires staging verification.
- Authenticated account deletion now has a server-side Edge Function and an in-app confirmation path. If a partner remains, shared records are retained and the departing member's author identifiers are anonymized; the final member's pair and private Storage folder are removed. The migration and Edge Function still need deployment and staging tests.
- A SQLCipher-encrypted Room outbox and WorkManager retry worker now cover JSON/PostgREST inserts and idempotent completion RPCs. Photo uploads, deletion of existing records, conflict resolution for simultaneous edits, and real-device acceptance are not yet covered. Manual refresh remains for reads; no realtime subscriptions are implemented.
- Release signing workflow exists and verifies APK/AAB signatures, but it requires configured signing secrets and a successful release run. The signed AAB has not yet been produced.

## Changes in this branch

- Updated Android Gradle Plugin to 8.13.2, Kotlin Gradle/Compose plugins to 2.3.10, and Gradle CI/release tasks to 8.13; these versions are within the current Kotlin/AGP compatibility ranges.
- Migrated the Kotlin JVM target to the Kotlin 2.3 `compilerOptions` DSL after CI exposed the old `kotlinOptions.jvmTarget` API as an error.
- Set `compileSdk` and `targetSdk` to 36.
- Updated Android CI and signed-release workflow to install Android SDK platform 36.
- Enabled Android 16 edge-to-edge system bars with contrast suitable for the app's dark theme; added safe-drawing insets to standalone pairing and settings screens.
- Added unit-test execution to the signed-release workflow before producing APK/AAB.
- Added migration `0009` and the authenticated `delete-account` Supabase Edge Function with private-photo cleanup and partner-preserving anonymization.
- Added in-app cloud export to a user-selected JSON file, including private memory photos.
- Added a SQLCipher-encrypted Room outbox and WorkManager retries for idempotent JSON writes and completion RPCs; queue status is visible in Settings.
- Added an external email-OTP account deletion page and a GitHub Pages deployment workflow. Pages deployment intentionally refuses to publish until project URL, publishable key, and legal contact fields are configured.

Reason: Google Play requires new apps and app updates submitted from 2026-08-31 to target Android 16 / API 36 or higher.

## Release blockers — do not publish until closed

A draft [Google Play Data Safety worksheet](PLAY_DATA_SAFETY_WORKSHEET.md) and [privacy policy](PRIVACY_POLICY_DRAFT.md) have been added from the current client behavior. Neither is ready to publish: reconcile them with the production backend, dependency scan, legal developer/contact details, and implemented deletion/export behavior.

### P0 — account and data lifecycle
- [~] Implement authenticated cloud-account deletion and partner-preserving shared-pair retention in code; deploy migration `0009` and Edge Function to staging, then verify end-to-end before release.
- [~] In-app deletion control and external email-OTP deletion page are implemented; deploy GitHub Pages and configure Supabase Auth redirects/SMTP before treating the web resource as public.
- [x] Define and implement partner retention: shared content remains for the remaining participant, author IDs are anonymized, and the final member's pair data is removed. Staging validation remains required.
- [~] Cloud export covers all pair content tables and private memory photos; verify large exports and deleted/missing media in staging. Local-only export remains separately available.

### P0 — backend security and integration
- [x] Apply migrations `0001`–`0009` to the connected Supabase project and run the read-only backend verification successfully. Confirm the target is the intended staging environment before further deployment.
- [x] Run `supabase/verification/verify_backend.sql` successfully against the connected project. Full two-member/third-account RLS tests remain open.
- [ ] Execute authorization tests using two members of one pair and a third unrelated account. Test read/insert/update/delete isolation for every table and private Storage objects.
- [ ] Test invite expiration, reuse, concurrent acceptance, full-pair rejection, and one-pair-per-user constraints.
- [ ] Verify configured Auth email confirmation, SMTP, redirect URLs, project quotas, backups, and secret handling.
- [ ] Review local fallback behavior: network/timeout failures after server commit can leave a local duplicate; distinguish uncertain outcomes and reconcile by stable operation IDs before claiming reliable sync.

### P1 — data reliability and product quality
- [~] SQLCipher-encrypted Room outbox and stable-ID/idempotent retry for JSON inserts and completion RPCs are implemented; add media upload, delete operations and conflict policy before claiming full offline sync.
- [~] WorkManager retry and permanent-vs-transient classification are implemented; pending/failed counts are shown in Settings. Verify on device, including sign-out and process death.
- [ ] Define conflict resolution and reconciliation rules before enabling automatic background sync.
- [ ] Add repository, auth/pairing, migration, and Compose UI tests.
- [ ] Test cold start, token refresh/rotation, sign-out, offline mode, process death, and two-device synchronization.

### P1 — Google Play and release operations
- [ ] Verify the API 36 branch build and signed release workflow.
- [ ] Configure and validate release signing secrets; enable Play App Signing and protect a keystore backup.
- [ ] Confirm final application name/branding, package ID `com.duo.app`, version name/code, developer identity, and support contact.
- [~] HTML privacy policy and external deletion-request page plus Pages deployment workflow are prepared. Fill legal/operator and Supabase fields, enable GitHub Pages, deploy from `main`, and verify public HTTPS URLs.
- [ ] Complete accurate Data Safety and account/data deletion declarations.
- [ ] Prepare store listing text, screenshots, icon, feature graphic, content rating, target audience, and testing tracks.
- [ ] Run internal/closed testing and staged rollout after device QA.
- [ ] Verify edge-to-edge status/navigation bar spacing and contrast on Android 15/16 devices, including gesture and three-button navigation.

## Current release decision

**Not release-ready.** API 36 configuration and the new deletion/export/outbox code are in place, but CI must pass. Staging migration/RLS and deletion tests, public legal-page deployment, signed AAB, full offline-media/conflict handling, Play Console declarations, and two-device QA remain open.

The connected Supabase project was inspected directly. No Play Console state, signing-secret availability, or physical-device result is inferred from repository access.
