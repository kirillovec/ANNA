# DUO — Android app for two

A private, Android-first shared space for two people. Built with Kotlin and Jetpack Compose, with a dark premium visual direction.

## Included in this repository

- Five-section app shell: Home, Chat, Memories, Shared Life, and Closer.
- Pairing screen scaffold with clearly marked demo-only invitation code.
- Android Gradle project and GitHub Actions workflow that builds a debug APK and uploads it as the `DUO-debug-apk` artifact.

## Current limitations

This is an early UI/build scaffold, not a finished production app. The pairing code is not real and does not connect devices. Chat, media sync, calendar, budget, games, authentication, realtime, offline sync, and push notifications are not yet implemented. Do not treat demo data as shared or persistent.

## Build

Open the project in Android Studio (Ladybug or newer), sync Gradle, and run the `app` configuration.

Every push to `main` or `master` runs the Android CI workflow. On success, download the `DUO-debug-apk` artifact from the Actions run. This debug APK is for testing; a signed release APK requires a release keystore.

## Backend security

When Supabase integration is implemented, use Row Level Security and only a publishable/anon client key in the app. Never embed a Supabase service-role key in the APK.


## Backend foundation (v0.2 preparation)

The repository now includes:
- `supabase/migrations/0001_duo_schema.sql`: pair membership, one-time invite RPCs, messages, memories, tasks, events, shopping, expenses, moods, wishes, answers, RLS policies, and a private media bucket.
- `SUPABASE_SETUP.md`: project setup and client-key safety instructions.
- `ARCHITECTURE.md`: target architecture and offline-sync/security boundaries.

The migration is committed but **has not been applied to a live Supabase project or tested against a provisioned database**. The Android app does not yet call these RPCs or synchronize data. Follow the setup guide before attempting integration.

## Build status

The debug APK build has passed in GitHub Actions. The APK is a development build and is not release-signed. A production release still requires backend integration, functional tests, a release signing key stored outside source control, privacy/data-deletion flows, and release QA.
