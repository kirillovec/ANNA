# Release readiness audit — 2026-12-06

Scope: static repository review of the current release-hardening branch. This document distinguishes code/configuration evidence from checks that require a live Supabase project, Play Console access, or physical devices.

## Verified in repository

- Android CI on commit `d4676db2ec240cbacc92be1fe250518b8c31efcf` completed successfully: unit tests, debug APK build, APK existence check, and artifact upload all passed.
- Pure input validation has unit tests for invite-code format, amount parsing/rounding/overflow, strict calendar dates, and Stockholm daylight-saving gaps/overlaps.
- Local preferences use AndroidX EncryptedSharedPreferences backed by Android Keystore. Legacy plaintext preferences are cleared only after encrypted migration commits successfully.
- Supabase migrations `0001`–`0008` define pair membership, one-time hashed invitations, pair-scoped RLS, private media storage, and restricted update grants for shared records.
- The backend verification SQL checks schema objects, RLS enabled flags, RPC/table privileges, private bucket existence, and protected column grants. It is a schema/privilege smoke check, not an end-to-end RLS penetration test.
- The app's export is explicitly local-only. Local-data deletion clears local records and stored auth tokens; it does not delete the cloud account or shared server data.
- The app has no durable Room outbox, WorkManager retry, or realtime subscriptions. Sync refresh is manual.
- Release signing workflow exists and verifies APK/AAB signatures, but it requires configured signing secrets and a successful release run.

## Changes in this branch

- Updated Android Gradle Plugin to 8.13.2, Kotlin Gradle/Compose plugins to 2.3.10, and Gradle CI/release tasks to 8.13; these versions are within the current Kotlin/AGP compatibility ranges.
- Migrated the Kotlin JVM target to the Kotlin 2.3 `compilerOptions` DSL after CI exposed the old `kotlinOptions.jvmTarget` API as an error.
- Set `compileSdk` and `targetSdk` to 36.
- Updated Android CI and signed-release workflow to install Android SDK platform 36.
- Enabled Android 16 edge-to-edge system bars with contrast suitable for the app's dark theme; added safe-drawing insets to standalone pairing and settings screens.
- Added unit-test execution to the signed-release workflow before producing APK/AAB.

Reason: Google Play requires new apps and app updates submitted from 2026-08-31 to target Android 16 / API 36 or higher.

## Release blockers — do not publish until closed

A draft [Google Play Data Safety worksheet](PLAY_DATA_SAFETY_WORKSHEET.md) and [privacy policy](PRIVACY_POLICY_DRAFT.md) have been added from the current client behavior. Neither is ready to publish: reconcile them with the production backend, dependency scan, legal developer/contact details, and implemented deletion/export behavior.

### P0 — account and data lifecycle
- [ ] Implement authenticated cloud-account deletion, including all user-associated data and a documented shared-pair retention rule.
- [ ] Provide an in-app account deletion request path and an externally accessible web deletion request resource.
- [ ] Decide and implement whether deleting either member removes the pair's shared content or transfers/retains it for the other member; disclose the policy.
- [ ] Provide complete cloud export or clearly scope export and Data Safety disclosures to what is actually exported.

### P0 — backend security and integration
- [ ] Apply migrations `0001`–`0008` to a dedicated staging Supabase project.
- [ ] Run `supabase/verification/verify_backend.sql` successfully in staging.
- [ ] Execute authorization tests using two members of one pair and a third unrelated account. Test read/insert/update/delete isolation for every table and private Storage objects.
- [ ] Test invite expiration, reuse, concurrent acceptance, full-pair rejection, and one-pair-per-user constraints.
- [ ] Verify configured Auth email confirmation, SMTP, redirect URLs, project quotas, backups, and secret handling.
- [ ] Review local fallback behavior: network/timeout failures after server commit can leave a local duplicate; distinguish uncertain outcomes and reconcile by stable operation IDs before claiming reliable sync.

### P1 — data reliability and product quality
- [ ] Introduce Room entities/DAOs and a durable outbox with stable operation IDs and idempotent upserts.
- [ ] Add WorkManager retry with transient/permanent failure classification and visible pending/failed states.
- [ ] Define conflict resolution and reconciliation rules before enabling automatic background sync.
- [ ] Add repository, auth/pairing, migration, and Compose UI tests.
- [ ] Test cold start, token refresh/rotation, sign-out, offline mode, process death, and two-device synchronization.

### P1 — Google Play and release operations
- [ ] Verify the API 36 branch build and signed release workflow.
- [ ] Configure and validate release signing secrets; enable Play App Signing and protect a keystore backup.
- [ ] Confirm final application name/branding, package ID `com.duo.app`, version name/code, developer identity, and support contact.
- [ ] Publish a public, non-editable privacy policy and deletion-request page; link both in app and Play Console as required.
- [ ] Complete accurate Data Safety and account/data deletion declarations.
- [ ] Prepare store listing text, screenshots, icon, feature graphic, content rating, target audience, and testing tracks.
- [ ] Run internal/closed testing and staged rollout after device QA.
- [ ] Verify edge-to-edge status/navigation bar spacing and contrast on Android 15/16 devices, including gesture and three-button navigation.

## Current release decision

**Not release-ready.** API 36 configuration is in place, but the post-change CI run must pass. Account deletion, external deletion resource, staging RLS tests, durable sync, complete cloud export, privacy policy, Play Console declarations, and physical-device QA remain open.

No live Supabase project, Play Console state, signing-secret availability, or physical-device result is inferred from repository access.
