# DUO — architecture

## Android
- Kotlin + Jetpack Compose, minSdk 26.
- UI разделён на Home, Chat, Memories, Shared Life, Closer.
- Local-first direction: DataStore for preferences/session metadata; Room for durable offline entities; WorkManager for retryable sync; Android Keystore for local encryption keys.
- Supabase Auth + Postgres + Realtime + private Storage for shared state and media.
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
The 0.1.0 APK is a UI/build scaffold. The SQL migration is a backend foundation, not a deployed service. Authentication, RPC wiring, realtime subscriptions, offline queue, media upload, and production QA remain implementation work.
