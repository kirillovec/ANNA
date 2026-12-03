# DUO — architecture

## Android
- Kotlin + Jetpack Compose, minSdk 26.
- UI разделён на Home, Chat, Memories, Shared Life, Closer.
- Current 0.4 local-first MVP: encrypted SharedPreferences via AndroidX Security Crypto / Android Keystore for messages, memories, tasks, mood and wishes; legacy unencrypted v0.1 preferences are migrated and cleared after migration.
- Next local-first layer: Room for durable offline entities; WorkManager for retryable sync; DataStore for preferences/session metadata.
- Supabase Auth + Postgres REST for account, pair invitations and basic chat; Realtime + private Storage remain planned for shared state and media.
- Repository interfaces isolate UI from remote provider and allow a local demo mode.

## Data ownership and isolation
- Every shared record carries pair_id.
- A user may belong to one pair; a pair has at most two members.
- Postgres RLS is the security boundary. Client-side filtering is not authorization.
- Private media is stored under pair/user paths and read through authenticated Storage policies.
- Invitation codes are one-time, expire after 24 hours, and are stored as SHA-256 hashes. RPC locks invite row during acceptance.

## Planned sync
1. Write to local Room with pending_sync state.
2. Enqueue WorkManager sync.
3. Upsert server record with stable UUID.
4. Reconcile server updates using updated_at / created_at.
5. Keep unsent operations on transient network failures; surface permanent validation/auth failures.

## Release security
- No service-role key, database password, signing key, or JWT secret in source or APK.
- Release signing key stored outside repository; CI secrets used only for signing.
- Enable RLS on every user-data table; test cross-pair reads and writes.
- Private bucket only; validate MIME type and size.
- Provide account deletion, data export, privacy policy, and backup/restore procedure before public release.

## Current implementation boundary
The current 0.5.0 APK is a local-first MVP. Account registration/login, invite creation/acceptance, chat send/load, memories, tasks, shopping, mood and wishes are wired to Supabase when configured. Chat and list refresh is manual; failed sends fall back to local storage without automatic retry. Mood history is shared when configured. Local records and auth tokens are encrypted at rest; export and local erase controls are available. The SQL migrations are not deployed to a live project. Realtime, robust offline queue, photo upload, realtime, robust offline retry, relationship games, push notifications, and production QA remain implementation work.
