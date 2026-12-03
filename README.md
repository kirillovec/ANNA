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
