# DUO 0.7.0 / 1.0 Release Checklist

Related issue: #1

## Backend

- [ ] Supabase project created
- [ ] All migrations `0001`–`0008` applied in order
- [ ] `verify_backend.sql` executed successfully
- [ ] RLS policies tested (cross-pair read/write must fail)
- [ ] Anon/publishable key only in client; service role never in APK
- [ ] Private Storage bucket policies verified
- [ ] Invite RPC: one-time, expiry, concurrent acceptance lock tested

## Android client

- [ ] `SUPABASE_URL` + `SUPABASE_PUBLISHABLE_KEY` available via Gradle properties / CI secrets
- [ ] Registration + login works
- [ ] Pair invite creation + QR + acceptance works end-to-end
- [ ] Chat send/load (manual refresh is acceptable for 0.7)
- [ ] Memories / Tasks / Shopping / Mood / Wishes CRUD
- [ ] Local encryption still works offline
- [ ] Export + local data wipe work
- [ ] No crashes on cold start without network

## Architecture / code quality

- [ ] `DuoApp.kt` split into screens + data layer (see ROADMAP.md)
- [ ] Room introduced for durable entities
- [ ] WorkManager offline queue present
- [ ] At least basic unit tests for store / repository

## Release

- [ ] `ANDROID_KEYSTORE_*` secrets configured
- [ ] Manual dispatch of `release.yml` produces signed APK + AAB
- [ ] `compileSdk` / `targetSdk` set to API 36 or higher for new Play submissions (2026-08-31 requirement)
- [ ] versionCode / versionName bumped for the actual release candidate
- [ ] Public, non-editable Privacy Policy URL linked in app and Play Console
- [ ] Data Safety and account/data deletion declarations completed accurately
- [ ] In-app cloud-account deletion implemented and tested
- [ ] External account/data deletion request URL is live and linked in Play Console
- [ ] Shared-pair data retention/deletion semantics documented and implemented
- [ ] Complete cloud export or accurate local-only export disclosure
- [ ] Debug APK artifact still builds on every push

## Security

- [ ] No secrets in source or public artifacts
- [ ] ProGuard/R8 rules verified for release
- [ ] Two paired test accounts + one unrelated account pass table and private Storage isolation tests
- [ ] Real-device QA completed on at least two Android devices
- [ ] Keystore backed up offline

---

When all **Must** items from ROADMAP 0.7.0 and the items above are done, close issue #1 and tag `v0.7.0`.
