# DUO — architecture

## Android client

- Kotlin + Jetpack Compose, minSdk 26, target/compile SDK 35.
- UI entry point: `DuoApp.kt` (navigation shell). Screen modules: Home, Chat, Memories, Shared Life, Closer, Pairing and Settings.
- `data/LocalStore.kt` owns encrypted local preferences through AndroidX Security Crypto / Android Keystore. It migrates legacy `duo_local_v1` values before clearing the old store.
- `data/SupabaseClient.kt` contains Supabase Auth, PostgREST, RPC and private Storage requests.
- Local records and auth tokens are encrypted at rest. The settings export currently exports local content records only; it is not a full cloud-account export.
- Room, WorkManager and DataStore dependencies are present/planned, but the current persistence and sync implementation does not yet use a durable Room outbox or scheduled retry worker.

## Current feature boundary

When Supabase URL and publishable/anon key are configured and migrations are applied, the client supports:

- Email registration/login, refresh-token renewal, sign-out and one-time pair invitations.
- Shared chat, memories, private photo upload/download, tasks, shopping, calendar events, expenses, mood, wishes and question answers.
- Local-only fallback records when no pair/server is configured or a cloud write fails.

Chat and list refresh is manual. There are no realtime subscriptions and no automatic retry/reconciliation of local fallback records. A successful Android build does not prove a live Supabase project is configured or that the policies have passed runtime authorization tests.

## Data ownership and isolation

- Every shared record carries `pair_id`.
- A user may belong to one pair; a pair has at most two members.
- Postgres Row Level Security (RLS) is the authorization boundary. Client-side filtering is not authorization.
- Pair invitations are created/accepted only through security-definer RPCs. Codes are one-time, expire after 24 hours, and are stored as SHA-256 hashes.
- Private media uses the non-public `duo-private` Storage bucket and pair/user-scoped object paths.
- Migration `0008` allows both pair members to update shared business fields while column-level grants protect `pair_id` and `created_by` from client changes.

## Planned sync architecture

1. Persist domain entities and an outbox operation with stable IDs in Room.
2. Enqueue WorkManager jobs for retryable synchronization.
3. Upsert server records idempotently; avoid duplicate sends after uncertain network responses.
4. Reconcile remote updates and local pending changes using explicit version/timestamp rules.
5. Keep transient failures pending; surface permanent validation/auth failures without silently discarding user data.
6. Mark each record as local-only, pending, synced or failed in the UI.

## Release security and operational gates

- Never embed a Supabase service-role key, database password, signing key or JWT secret in source or APK. The Android app uses only a publishable/anon key.
- Apply migrations `0001`–`0008` to a staging project and run `supabase/verification/verify_backend.sql`.
- Run authorization tests with two members of one pair and a third unrelated account. Verify table CRUD, invite expiry/reuse/concurrency and private Storage isolation.
- Implement account deletion and define shared-pair data retention semantics.
- Clearly distinguish local export from full account export; add privacy policy and backup/restore guidance.
- Add unit, repository, migration and UI tests. CI currently builds a debug APK; a successful build is not a substitute for these tests.
- Complete real-device QA and verify release signing/artifact provenance before public distribution.
