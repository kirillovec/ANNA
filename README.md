# DUO — Android app for two

A private, Android-first shared space for two people. Built with Kotlin and Jetpack Compose, with a dark premium visual direction.

**License:** [MIT](LICENSE)  
**Current version:** 0.7.0 (release candidate; not yet approved for public release)  
**Roadmap:** [ROADMAP.md](ROADMAP.md)  
**Release checklist:** [docs/RELEASE_CHECKLIST.md](docs/RELEASE_CHECKLIST.md)

## Included in this repository

- Five-section app shell: Home, Chat, Memories, Shared Life, and Closer.
- Encrypted local-first storage for chat fallback, memories, tasks, shopping, mood and wishes.
- Supabase email registration/login, one-time pair invitations with a QR code, and initial REST sync for chat, memories, tasks, shopping, mood and wishes when the backend is configured.
- Encrypted local storage using AndroidX Security Crypto / Android Keystore, including migration from the earlier plaintext local store.
- Settings screen with text export and confirmed local-data deletion.
- Pairing flow with real Supabase authentication and invitation RPCs; it never generates fake invitation codes.
- Android Gradle project and GitHub Actions workflow that builds a debug APK and uploads it as the `DUO-debug-apk` artifact.

## Current limitations

Version 0.6.0 is a local-first MVP, not a finished production app. Local records and auth tokens are encrypted on-device. Supabase email registration/login, pair invitations with QR display, and basic shared operations for chat, memories, tasks, shopping, mood, wishes, calendar events and expenses are wired in the Android client. They require a provisioned Supabase project, applied migrations, and the two public client settings as GitHub Actions secrets. Chat and list refresh is manual; realtime subscriptions and automatic offline retry are not implemented. Photo selection and private Supabase Storage upload/download are implemented in the client but require a configured backend. Relationship games, realtime subscriptions, automatic offline retry, and push notifications remain unimplemented.

See **[ROADMAP.md](ROADMAP.md)** for the prioritized path to 0.7.0 and 1.0.0.

## Build

Open the project in Android Studio (Ladybug or newer), sync Gradle, and run the `app` configuration.

Every push to `main` or `master` runs the Android CI workflow. On success, download the `DUO-debug-apk` artifact from the Actions run. This debug APK is for testing; a signed release APK requires a release keystore.

## Backend security

The Android client uses only a Supabase publishable/anon key. Row Level Security is the data-access boundary. Never embed a Supabase service-role key in the APK.

## Backend foundation

The repository includes:
- `supabase/migrations/0001`–`0008`: schema, pair membership, one-time invite RPCs, shared content tables, RLS policies, private media bucket, and hardening grants.
- `SUPABASE_SETUP.md`: project setup and client-key safety instructions.
- `ARCHITECTURE.md`: target architecture and offline-sync/security boundaries.

The migrations are committed but **have not been applied to a live Supabase project or tested against a provisioned database**. Follow the setup guide to activate account, pairing, and shared-data flows.

## Release signing

A separate `Android Release` workflow builds a signed APK and AAB when manually dispatched or when a `v*` tag is pushed. Configure these repository Actions secrets first:

- `ANDROID_KEYSTORE_BASE64` — base64-encoded JKS/PKCS12 signing keystore.
- `ANDROID_KEY_ALIAS` — key alias.
- `ANDROID_KEYSTORE_PASSWORD` — keystore password.
- `ANDROID_KEY_PASSWORD` — key password.

Keep the keystore and passwords in a secure password manager and a protected backup. Do not commit the keystore or place it in a public artifact.
