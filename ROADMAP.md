# DUO Roadmap

Current version: **0.7.0 release candidate** (not release-ready; see [release audit](docs/RELEASE_AUDIT_2026-12-06.md))

## Status summary

| Area | Status |
|------|--------|
| Local encrypted storage | Done |
| Auth + pairing (Supabase) | Done (needs live project) |
| Chat / Memories / Tasks / Shopping / Mood / Wishes | Done (manual refresh) |
| Closer games | Partial («Что выберешь?») |
| Calendar + Budget screens | Present |
| Room + offline queue | Not started |
| Realtime | Not started |
| Push | Not started |
| Production signing + privacy | Partial |

---

## 0.7.0 — Hardening (target)

### Must
- [ ] Apply all Supabase migrations to a live project and run `supabase/verification/verify_backend.sql`
- [ ] End-to-end test: register → invite → accept → chat + shared lists
- [ ] Split `DuoApp.kt` into screen-level files + thin ViewModels / Repository
- [ ] Introduce Room for durable entities (messages, memories, tasks, shopping, mood, wishes)
- [ ] WorkManager offline queue with `pending_sync` state
- [ ] Automatic retry on transient network errors
- [ ] Unit tests for LocalStore / Repository / invite flow
- [ ] Close security gaps listed in ARCHITECTURE.md

### Should
- [ ] Supabase Realtime for chat and shared lists
- [ ] Photo upload/download against private Storage bucket
- [ ] Account deletion + data export that also cleans server data
- [ ] Privacy Policy page / link
- [ ] Release keystore secrets configured and tested via `release.yml`

### Nice
- [ ] More Closer games
- [ ] Push notifications (FCM)
- [ ] Basic instrumentation / UI tests

---

## 1.0.0 — Production readiness

- [ ] Full offline-first with conflict resolution (`updated_at`)
- [ ] Production QA on real devices
- [ ] Signed release APK/AAB published
- [ ] Rate limits / abuse protection on invite RPCs
- [ ] Monitoring / crash reporting (optional)
- [ ] App Store / Play Console listing assets

---

## Modularization plan for `DuoApp.kt`

Current file is ~1200 lines. Suggested split:

```
app/src/main/java/com/duo/app/
├─ ui/
│   ├─ DuoApp.kt              # shell + navigation only
│   ├─ HomeScreen.kt
│   ├─ ChatScreen.kt
│   ├─ MemoriesScreen.kt
│   ├─ SharedLifeScreen.kt
│   ├─ CloserScreen.kt
│   ├─ SettingsScreen.kt
│   ├─ PairingScreen.kt      # already exists
│   └─ components/           # shared UI pieces
├─ data/
│   ├─ LocalStore.kt         # extract encrypted prefs logic
│   ├─ models/               # DuoMessage, DuoTask, …
│   ├─ repository/
│   │   ├─ DuoRepository.kt
│   │   └─ SupabaseDuoRepository.kt
│   └─ SupabaseClient.kt     # already exists
└─ sync/
    ├─ SyncWorker.kt
    └─ PendingOperation.kt
```

Do the split incrementally: extract one screen at a time, keep the app compiling after each step.
