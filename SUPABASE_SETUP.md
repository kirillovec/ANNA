# DUO — подключение Supabase

Эта инструкция подготавливает облачный backend приложения «Анна». SQL-схема хранится в репозитории; сам проект Supabase должен быть создан владельцем аккаунта и подключён к сборке. Не вставляйте секреты в чат.

## Текущий статус проверки
Последний GitHub Actions smoke test подтвердил, что `SUPABASE_URL` и `SUPABASE_PUBLISHABLE_KEY` заданы, Supabase Auth endpoint отвечает, а REST/RPC проверки не получили ошибок о пропавших таблице пары или RPC приглашений. Это не заменяет полную проверку RLS и Storage. После настройки обязательно выполните `supabase/verification/verify_backend.sql` в SQL Editor и проверьте пару на двух отдельных аккаунтах.

## 1. Создать бесплатный проект
1. Откройте https://supabase.com/dashboard и создайте проект.
2. Сохраните пароль БД в своём менеджере паролей.
3. В Project Settings → API скопируйте Project URL и publishable key (или legacy anon key).

## 2. Применить схему
1. Откройте SQL Editor → New query.
2. Примените все timestamped SQL-файлы из `supabase/migrations/` в порядке возрастания версии. Имена файлов начинаются с точной версии из Supabase migration history; не сортируйте по описанию и не пропускайте версии.
3. `0007` задаёт SQL-привилегии роли `authenticated` и RPC-функции отметок выполнения. `0008` исправляет права на совместное редактирование задач, событий, покупок и желаний: оба участника могут менять общие поля, но не могут подменять автора или пару.
4. После миграций выполните `supabase/verification/verify_backend.sql` в SQL Editor. Скрипт проверяет наличие таблиц, включённый RLS, права на RPC и приватность Storage bucket; он не создаёт и не изменяет пользовательские данные.
5. В Authentication → Providers включите Email.
6. Для первого теста используйте два отдельных тестовых email-аккаунта. Не отключайте email confirmation в рабочем проекте; если для локального теста временно отключаете, включите обратно до публикации и настройте SMTP.

Если SQL Editor показывает ошибку, остановитесь на этом файле и не запускайте следующие миграции до устранения ошибки.

## 3. Подключить Android-сборку

В приложении подготовлены Supabase Auth (регистрация/вход и обновление сессии), RPC приглашений и REST-интеграции для чата, воспоминаний/фото, задач, покупок, календаря, расходов, настроения, желаний и ответов. Эти функции не становятся облачными до применения миграций и подключения проекта.

1. В GitHub откройте репозиторий `kirillovec/ANNA`.
2. Перейдите в Settings → Secrets and variables → Actions.
3. Проверьте наличие repository secrets (если отсутствуют — создайте):
   - `SUPABASE_URL` — Project URL из Supabase.
   - `SUPABASE_PUBLISHABLE_KEY` — publishable key (или legacy anon key).
4. Запустите Actions → Android CI → Run workflow либо отправьте новый commit. Новый APK будет собран с этими параметрами.
5. При локальной сборке передайте Gradle properties `SUPABASE_URL` и `SUPABASE_PUBLISHABLE_KEY`.

**Никогда не добавляйте service_role key, пароль БД или JWT secret в Android, GitHub Actions artifacts или публичные файлы.** Publishable/anon key предназначен для клиентского приложения; безопасность данных обеспечивается RLS, а не сокрытием этого ключа.

## 4. Подключение двух пользователей
После входа первого пользователя:
- вызовите RPC `duo_create_pair_invite` без аргументов; он создаёт приватную пару при первом вызове и возвращает одноразовый код на 24 часа;
- второй пользователь регистрируется/входит в отдельный аккаунт и вызывает `duo_accept_pair_invite` с параметром `input_code`;
- пара ограничена двумя участниками; один пользователь не может состоять в нескольких парах.

Код приглашения хранится в БД только в виде SHA-256-хеша. Сами приглашения нельзя создавать прямым INSERT из клиента.

## 5. Проверка безопасности и функций
Проверяйте на двух аккаунтах, которые принадлежат одной паре, и третьем аккаунте, который в пару не входит:
- оба участника видят общий чат, воспоминания, фото, задачи, покупки, события, расходы, настроение, желания и ответы;
- оба участника могут создавать общие задачи/события/покупки/желания и менять их состояние;
- участник не может подменить автора записи;
- третий аккаунт не читает и не изменяет данные пары и не получает доступ к закрытому Storage bucket;
- фото загружаются только в путь `<pair_uuid>/<user_uuid>/<filename>` внутри приватного bucket `duo-private`; размер файла ограничен 20 MiB, ролик — 60 секундами;
- приглашение истекает через 24 часа, не принимается повторно, а пара не может получить третьего участника;
- выход из аккаунта завершает серверную сессию; истёкшая сессия обновляется refresh token.

До публичного релиза дополнительно проверьте удаление аккаунта и каскадное удаление его пары/данных по утверждённой политике хранения, настройте резервное копирование и лимиты проекта. Не используйте реальные личные данные в тестовых аккаунтах.

## 6. Ограничения
Пока владелец проекта не создал Supabase и не применил миграции, облачный backend нельзя считать развёрнутым или проверенным в реальной среде. Бесплатный тариф Supabase имеет квоты и ограничения, которые могут меняться; он не гарантирует безлимитное хранение, трафик или круглосуточную доступность.


## 7. Auth providers for Anna v0.7

The Android app supports:
- Email/password registration and sign-in, email confirmation, and password recovery.
- Opening shared pair-invitation deep links (`anna://pair/invite?code=...`) in the app, with the invite code prefilled.
- Google OAuth in the browser, returning to the app through `anna://auth/callback`.
- Phone sign-in through SMS one-time passwords.

### Google OAuth
1. In Supabase → Authentication → URL Configuration, add `anna://auth/callback` to the allowed Redirect URLs.
2. In Google Cloud Console, create a Web OAuth client.
3. Add the Supabase callback URL shown by the Google provider settings (usually `https://<project-ref>.supabase.co/auth/v1/callback`) to the Web OAuth client's Authorized redirect URIs.
4. In Supabase → Authentication → Providers → Google, enable Google and enter the Web Client ID and Client Secret.
5. The app opens Supabase's Google authorization endpoint and receives the session at `anna://auth/callback`. The app package remains `com.duo.app`; the callback scheme is `anna`.

### Email
1. In Supabase → Authentication → Providers → Email, enable Email.
2. Keep email confirmation enabled for production.
3. Configure SMTP for reliable delivery of confirmation and password recovery messages.
4. Ensure the confirmation and recovery redirect destinations are allowed by the URL Configuration.

### Phone / SMS
1. In Supabase → Authentication → Providers → Phone, enable phone authentication.
2. Configure a supported SMS provider and its credentials in Supabase.
3. Set the SMS OTP template and rate limits.
4. Test with a verified test number before production. SMS provider usage can be billed separately; Supabase Auth itself does not make SMS delivery free.

### Final checks
- Confirm the Google callback, email confirmation link, and password recovery link return to the expected app/web destination.
- Test OTP request limits, expired codes, wrong codes, and resend behavior.
- Test a separate account for each sign-in method. Do not merge identities based only on matching email/phone strings.
- Google OAuth and phone sign-in are unavailable until their respective providers are configured in the Supabase dashboard.


## 8. Private chat video (v0.8+)
Migration `20261208204349_anna_diary_media_and_account_retention.sql` extends the private `duo-private` bucket MIME allowlist, creates the shared date-based diary table with RLS and explicit Data API grants, and includes diary-author anonymization in account deletion. The app accepts videos up to 60 seconds and 20 MiB. Keep the bucket private and preserve the member-only Storage policies created by migration 0001. The app creates a signed viewing URL that expires after 10 minutes.

## 9. Invitation links and shared activities (v0.9+)
- The invite screen can share a deep link: `anna://pair/invite?code=XXXXXXXXXX`. Android opens the app and pre-fills the one-time invitation code. The QR code encodes the same link. The recipient must have the app installed; otherwise, use the displayed 10-character code manually.
- The Chat screen detects HTTP/HTTPS links in messages and offers an explicit "Открыть ссылку" action. Android opens the URL using an installed browser or compatible app.
- The Games screen includes a "Чем заняться" mode with home, outdoor, romantic, teamwork, and seven-day challenge ideas. A selected idea can be added to the shared wishes list when Supabase is configured, or saved locally otherwise.


## 10. Shared diary (v0.10)
Migration `0010_diary_entries.sql` creates a date-based shared diary. Both members of the same pair can read, add, update and delete entries; each entry has a date, text body and optional photo path in the existing private `duo-private` Storage bucket. The Android diary opens on today's date, lets users browse months, marks dates with entries and uploads one photo per new entry (20 MiB Storage limit). Apply migration 0010 before using the shared diary. Existing migrations are not applied automatically by the app.


## 10. Offline sync and account switching (v0.10)
- Pending writes, deletes and photo/video uploads are stored in the SQLCipher-encrypted Room outbox.
- Each queued operation is bound to the Supabase user ID that created it. The worker only reads and replays operations for the currently signed-in account.
- Signing out cancels the active sync worker but does not erase the outbox. Signing in again as the same user schedules replay; another account cannot consume the previous user's operations.
- An expired refresh token pauses replay and leaves operations retryable until interactive sign-in. Network failures use WorkManager backoff.
- Do not clear the encrypted outbox as part of ordinary sign-out. Account deletion is a separate, explicit operation.


Before release, enable Supabase Auth leaked-password protection in Dashboard → Authentication → Security and Protection. The connected database checks cannot change this Auth dashboard setting; it remains a project-level release gate.
