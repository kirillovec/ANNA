# DUO — Android app for two

A private, Android-first shared space for two people. Built with Kotlin and Jetpack Compose, with a dark premium visual direction.

## Included in this repository

- Five-section app shell: Home, Chat, Memories, Shared Life, and Closer.
- Local-only chat drafts, memories, tasks, mood and wishes with on-device persistence.
- Encrypted local storage using AndroidX Security Crypto / Android Keystore, including migration from the earlier plaintext local store.
- Settings screen with text export and confirmed local-data deletion.
- Pairing screen that explicitly explains server setup is required; no fake invite codes are generated.
- Android Gradle project and GitHub Actions workflow that builds a debug APK and uploads it as the `DUO-debug-apk` artifact.

## Current limitations

Version 0.3.0 is a local-first MVP with an initial server-backed chat path, not a finished production app. Local records are encrypted and persist on the current device only. They are not sent to another person or synchronized. Supabase email registration/login, pair invitation RPC calls, and basic chat send/load are wired in the Android client. They require a provisioned Supabase project, applied migrations, and the two public client settings as GitHub Actions secrets. Chat refresh is manual; realtime subscriptions and automatic offline retry are not implemented. Memories, photos, tasks, calendar, shopping, budget, relationship games, and push notifications remain local or unimplemented.

## Build

Open the project in Android Studio (Ladybug or newer), sync Gradle, and run the `app` configuration.

Every push to `main` or `master` runs the Android CI workflow. On success, download the `DUO-debug-apk` artifact from the Actions run. This debug APK is for testing; a signed release APK requires a release keystore.

## Backend security

When Supabase integration is implemented, use Row Level Security and only a publishable/anon client key in the app. Never embed a Supabase service-role key in the APK.


## Backend foundation (v0.2 preparation)

The repository now includes:
- `supabase/migrations/0001_duo_schema.sql`: initial schema, pair membership, one-time invite RPCs, shared content tables, RLS policies, and a private media bucket.
- `0002_serialize_invite_acceptance.sql`: serializes invite acceptance per pair to prevent concurrent overfilling.
- `0003_shared_content_permissions.sql`: allows both pair members to manage shared plans and lists while keeping creator identity immutable.
- `0004_shared_completion_rpc.sql`: RLS-protected RPCs for marking shared tasks and wishes complete.
- `SUPABASE_SETUP.md`: project setup and client-key safety instructions.
- `ARCHITECTURE.md`: target architecture and offline-sync/security boundaries.

The migration is committed but **has not been applied to a live Supabase project or tested against a provisioned database**. The Android client calls Supabase Auth, invite RPCs, and the message REST endpoints when configured. The SQL migrations have not been applied to a live project and no end-to-end server test has been performed. Follow the setup guide to activate account, pairing, and chat flows.

## Build status

The debug APK build has passed in GitHub Actions. The APK is a development build and is not release-signed. Local export and deletion are implemented; production account deletion and backend data-retention policies still need implementation. A production release still requires backend integration, database/RLS tests, functional tests, a release signing key stored outside source control, privacy policy, and release QA.
