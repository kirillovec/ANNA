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
- [ ] versionCode / versionName bumped
- [ ] Privacy Policy ready
- [ ] Account deletion path documented
- [ ] Debug APK artifact still builds on every push

## Security

- [ ] No secrets in source or public artifacts
- [ ] ProGuard/R8 rules verified for release
- [ ] Keystore backed up offline

---

When all **Must** items from ROADMAP 0.7.0 and the items above are done, close issue #1 and tag `v0.7.0`.
