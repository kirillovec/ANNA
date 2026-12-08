# ANNA — Android app for two

A private, Android-first shared space for two people. Built with Kotlin and Jetpack Compose, with a warm, positive light visual direction.

## Included in this repository

- Six-section app shell: Home, Chat, Memories, Shared Life, Closer, and Couple Games.
- Encrypted local-first storage for chat fallback, memories, tasks, shopping, mood and wishes.
- Supabase email/password, Google OAuth and phone SMS OTP authentication, one-time pair invitations with a QR code, and initial REST sync for chat, memories, tasks, shopping, mood and wishes when the backend is configured.
- Encrypted local storage using AndroidX Security Crypto / Android Keystore, including migration from the earlier plaintext local store.
- Settings screen with text export and confirmed local-data deletion.
- Pairing flow with real Supabase authentication and invitation RPCs; it never generates fake invitation codes.
- Android Gradle project and GitHub Actions workflow that builds a debug APK and uploads it as the `DUO-debug-apk` artifact.

## Current limitations

Version 0.8.0 is a local-first MVP, not a finished production app. Local records and auth tokens are encrypted on-device. Supabase email/password, Google OAuth and phone SMS OTP authentication, pair invitations with QR display, and basic shared operations for chat, memories, tasks, shopping, mood, wishes, calendar events and expenses are wired in the Android client. They require a provisioned Supabase project, applied migrations, and the two public client settings as GitHub Actions secrets. Chat and list refresh is manual; realtime subscriptions and automatic offline retry are not implemented. Photo selection and private Supabase Storage upload/download are implemented in the client but require a configured backend. Couple question games cover relationship check-ins, trust, secrets, flirting, dreams, and a voluntary adults-only intimacy deck. The adult deck requires an in-app confirmation that both participants are 18+; any question can be skipped. Game answers are stored locally. Chat supports private photo/video uploads up to 20 MiB when Supabase Storage is configured; signed viewing links expire after 10 minutes. Realtime subscriptions, automatic offline retry, and push notifications remain unimplemented.

## Build

Open the project in Android Studio (Ladybug or newer), sync Gradle, and run the `app` configuration.

Every push to `main` or `master` runs the Android CI workflow. On success, download the `DUO-debug-apk` artifact from the Actions run. This debug APK is for testing; a signed release APK requires a release keystore.

## Backend security

The Android client uses only a Supabase publishable/anon key. Row Level Security is the data-access boundary. Never embed a Supabase service-role key in the APK.


## Backend foundation (v0.2 preparation)

The repository now includes:
- `supabase/migrations/0001_duo_schema.sql`: initial schema, pair membership, one-time invite RPCs, shared content tables, RLS policies, and a private media bucket.
- `0002_serialize_invite_acceptance.sql`: serializes invite acceptance per pair to prevent concurrent overfilling.
- `0003_shared_content_permissions.sql`: allows both pair members to manage shared plans and lists while keeping creator identity immutable.
- `0004_shared_completion_rpc.sql`: RLS-protected RPCs for marking shared tasks and wishes complete.
- `0005_shopping_completion_rpc.sql`: RLS-protected RPC for marking shared shopping items bought.
- `SUPABASE_SETUP.md`: project setup and client-key safety instructions.
- `ARCHITECTURE.md`: target architecture and offline-sync/security boundaries.

The migrations are committed but **have not been applied to a live Supabase project or tested against a provisioned database**. The Android client calls Supabase Auth, invite RPCs, and REST endpoints for chat, memories, tasks, shopping, mood, wishes, calendar events and expenses when configured. The SQL migrations have not been applied to a live project and no end-to-end server test has been performed. Follow the setup guide to activate account, pairing, and shared-data flows.

## Build status

The 0.5.0 and 0.6.0 development builds are tracked through GitHub Actions. Calendar and budget screens are present; cloud behavior remains dependent on a live Supabase project. The APK is a development build and is not release-signed. Local export and deletion are implemented; production account deletion and backend data-retention policies still need implementation. A production release still requires backend integration, database/RLS tests, functional tests, a release signing key stored outside source control, privacy policy, and release QA.


## Release signing

A separate `Android Release` workflow builds a signed APK and AAB when manually dispatched or when a `v*` tag is pushed. Configure these repository Actions secrets first:

- `ANDROID_KEYSTORE_BASE64` — base64-encoded JKS/PKCS12 signing keystore.
- `ANDROID_KEY_ALIAS` — key alias.
- `ANDROID_KEYSTORE_PASSWORD` — keystore password.
- `ANDROID_KEY_PASSWORD` — key password.

Keep the keystore and passwords in a secure password manager and a protected backup. Do not commit the keystore or place it in a public artifact. The release workflow fails early with a clear missing-secret message if signing configuration is incomplete. The app can still be built and tested as a debug APK without release-signing secrets.


## 8. Couple games and private chat media (v0.8.0)
- The Games tab contains question decks for getting to know each other, relationship check-ins, trust and secrets, flirting, intimacy, and shared plans.
- The intimacy deck is hidden behind an in-app confirmation that both participants are adults. Prompts are optional; either person may skip or stop.
- Game answers are currently stored on the device and included in the local export.
- Chat photo and video attachments use the private `duo-private` Supabase Storage bucket. Each file is limited to 20 MiB. The recipient opens an expiring signed link (10 minutes).
- Apply migration `0009_private_chat_video_media.sql` after the previous migrations to allow video MIME types in the existing private bucket.
- The Supabase project must have the bucket and pair-member Storage policies from migration 0001 applied. Media uploads cannot work in local-only mode.
