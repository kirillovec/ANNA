# Google Play Data Safety worksheet — DUO 0.7.0

**Status: draft for Play Console preparation, not a final disclosure.** Confirm every item against the production Supabase project, final SDK/dependency scan, and the actual release build before submitting the Data Safety form.

## Data categories visible in the current client/repository

| Data | Current client behavior | Purpose | Shared with paired member? |
|---|---|---|---|
| Email address | Sent to Supabase Auth for registration/login | Account creation and authentication | No, not through shared content tables |
| Password | Sent to Supabase Auth over HTTPS; not stored by LocalStore | Authentication | No |
| Auth/session tokens | Stored in encrypted local preferences | Keep the user signed in and authorize API calls | No |
| Account/pair identifiers | User ID and pair ID stored locally; pair membership stored in Supabase | Identify account and shared space | Pair ID is inherent in shared-space membership; user ID appears on authored records |
| Chat messages | Local fallback and Supabase `duo_messages` | Core communication | Yes |
| Memories and notes | Local fallback and Supabase `duo_memories` | Shared memories | Yes |
| Photos | Selected through Android Photo Picker; uploaded to private Supabase Storage when configured | Attach photos to memories | Yes, to members of the same pair |
| Tasks, shopping items, wishes | Local fallback and Supabase tables | Shared planning | Yes |
| Calendar events | Local fallback and Supabase `duo_events` | Shared planning | Yes |
| Expenses | Local fallback and Supabase `duo_expenses` (amount, currency, date, title) | Shared budgeting | Yes |
| Mood entries and question answers | Local fallback and Supabase tables | Relationship features | Yes |

## Processing and sharing

- The Android client uses a Supabase project configured by the release build. The release workflow now requires an HTTPS `SUPABASE_URL` and a publishable/anon key.
- Shared content is scoped to a pair in the database design. The migrations enable RLS and define pair-membership policies; this has not yet been runtime-tested against a live staging project.
- A paired participant is an intended recipient of shared messages, memories, photos, tasks, shopping, events, expenses, mood entries, wishes, and answers.
- Photos are stored in the non-public `duo-private` bucket. Runtime Storage authorization still needs staging verification.
- The current repository does not show an advertising SDK or analytics SDK integration. Re-check the final dependency tree and any production services before declaring that data is not shared for advertising or analytics.

## Security and user controls currently implemented

- Local records and auth/session tokens are stored using AndroidX EncryptedSharedPreferences backed by Android Keystore.
- Supabase requests use HTTPS when the release URL is correctly configured.
- The settings screen can export local records and clear local data. The export is **not** a complete cloud-account export.
- Clearing local data does **not** delete the Supabase account or shared cloud records.
- There is currently no complete in-app cloud-account deletion flow and no external deletion-request webpage.

## Mandatory work before completing the Play Console form

- [ ] Confirm the legal developer/operator name, support contact, country, and privacy contact.
- [ ] Confirm the production Supabase provider/region, retention, backups, logs, and applicable subprocessors.
- [ ] Decide and implement shared-pair data retention when one participant requests account deletion.
- [ ] Implement cloud-account and associated-data deletion, both in-app and through an external web resource.
- [ ] Decide whether complete cloud export will be implemented; otherwise disclose the local-only scope precisely.
- [ ] Verify actual RLS and Storage isolation with two paired accounts and a third unrelated account.
- [ ] Inspect the final release dependency tree and network behavior for additional data collection/sharing.
- [ ] Complete the Play Console Data Safety and Data deletion sections to match the verified production behavior.

Do not copy this worksheet verbatim into Play Console. The developer is responsible for making the declarations accurate for the shipped binary and configured backend.
