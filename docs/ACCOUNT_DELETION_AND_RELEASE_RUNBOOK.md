# Account deletion and legal-page deployment runbook

This is an operator checklist. Do not run it against production until the staging test matrix below passes.

## 1. Apply the database migration to staging

The new migration is `supabase/migrations/0009_privacy_preserving_account_deletion.sql`.

With the Supabase CLI authenticated and linked to the dedicated staging project:

```bash
supabase link --project-ref YOUR_STAGING_PROJECT_REF
supabase db push
```

Confirm migrations 0001–0009 are recorded as applied. Never put a service-role key in the Android app or Git repository.

## 2. Deploy the deletion Edge Function

```bash
supabase functions deploy delete-account
```

The function requires the standard Supabase Edge Function environment values:
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `SUPABASE_SERVICE_ROLE_KEY`

Keep the service-role key in Supabase's server-side secret store only. The function verifies the caller's JWT, retains all shared photos while a partner remains (or removes the entire pair Storage folder when the final member leaves), applies the pair-retention/anonymization transaction, and deletes the Auth user.

## 3. Verify deletion in staging

Create accounts A and B, pair them, and create records and photos from both accounts.

- Delete A while B remains: A can no longer sign in; B can still read all shared content and photos from both members; author IDs belonging to A are null; B can continue using the pair.
- Delete B after A has already left: the final pair and all its rows are removed; the pair's Storage folder is empty.
- Retry after a simulated Storage failure: membership and account must remain intact.
- Retry after the database cleanup succeeded but Auth deletion failed: the operation must complete safely without deleting B's content.
- Try calling the Edge Function without a JWT and with an expired JWT: both must be rejected.
- Verify that a user cannot invoke the service-role RPC directly.

Also test an account with no pair and a pair with only one member.

## 4. Publish the external deletion page

The public page is `docs/account-deletion.html`. Before deployment:
- Replace `REPLACE_WITH_HTTPS_SUPABASE_PROJECT_URL` and `REPLACE_WITH_SUPABASE_PUBLISHABLE_KEY` with the staging values for staging tests and production values for production.
- Configure Supabase Auth email OTP/SMTP and add the exact page URL to allowed redirect URLs.
- Confirm the email link returns to the page and the delete button invokes the deployed Edge Function successfully.

The GitHub Pages workflow deploys the `docs/` directory from `main`, and intentionally fails while legal or Supabase placeholders remain. In repository Settings → Pages, select **GitHub Actions** as the deployment source. The intended production URLs for this repository are:
- `https://kirillovec.github.io/DUO-Android/privacy-policy.html`
- `https://kirillovec.github.io/DUO-Android/account-deletion.html`

Do not submit these URLs to Google Play until Pages deployment succeeds and both pages load publicly over HTTPS.

## 5. Finish the privacy policy and Play disclosures

Complete the legal developer name, contact email, postal address/country, effective date, age group, actual hosting region, retention/backup periods, subprocessors, and request-processing timelines in `docs/privacy-policy.html` and `docs/PRIVACY_POLICY_DRAFT.md`. Verify every statement against the production environment and applicable law. The templates are not legal advice and must not be published with placeholders.

Update the Play Console Data Safety and account/data deletion sections to match the shipped binary and production services.

## 6. Signed Android App Bundle

The existing `.github/workflows/release.yml` builds and verifies a signed APK and AAB. It requires these repository Actions secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_PASSWORD`
- `SUPABASE_URL`
- `SUPABASE_PUBLISHABLE_KEY`

Use a dedicated release keystore, protect an offline backup, and enroll in Play App Signing. Do not create or upload the keystore to the repository. Trigger the release workflow only after the staging, security, and device-test gates pass. A successful debug APK build is not evidence of a signed AAB.

## 7. Physical two-device acceptance test

Use two separate Android devices and two distinct accounts:
- Pair A and B using an invite code.
- Send messages both directions; create a memory with a photo; add/complete tasks and shopping; create events and expenses; record mood, wishes and answers.
- Put device A in airplane mode, add several supported queued changes, force-stop the app, restore connectivity, and confirm the outbox drains exactly once.
- Repeat on device B and verify both devices converge after refresh/restart.
- Confirm an unrelated account C cannot read or modify pair data or fetch its private photos.
- Delete A and verify B retains the pair and shared content; then delete B and verify final cleanup.
- Test token expiry/refresh, sign-out with queued operations, process death, low storage, and failed photo upload.

The Room/WorkManager queue currently covers JSON/PostgREST inserts and idempotent completion RPCs. Photo uploads, deletion of existing records, conflict resolution for simultaneous edits, and real-device acceptance still require dedicated implementation/testing before claiming full offline sync.
