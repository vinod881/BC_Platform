# Automatic notifications

## Database tables (migration `V4__messaging.sql`)
| Table | Purpose |
|---|---|
| `message_log` | Outbox and history in one: every message to one person on one channel, with status, retries, provider, error, sender |
| `message_templates` | Editable texts per code and language (EN, KN, MR seeded) |
| `campaigns`, `campaign_members` | Scheduled greetings and broadcasts, and their selected members |
| `job_runs` | Which daily run finished for which date (no double sending after a restart) |
| `members` (+`email`, `language`) | Contact e-mail and message language |
| `payments` (+`fine_amount`, `fine_applied_at`) | The fine. `amount_due` always holds base amount + fine |
| `settings` (+14 keys) | All reminder, fine, channel and retry options |

## API (all need a logged-in admin)
- `GET /api/messaging/status` channels, provider, configured or not, today's run
- `GET /api/messaging/stats?from&to&groupId&memberId&type&channel`
- `GET /api/messaging/history?from&to&groupId&memberId&type&status&channel&q&page&size`
- `GET /api/messaging/history/export` same filters, Excel
- `POST /api/messaging/history/{id}/retry` give a failed message new attempts
- `GET|PUT /api/messaging/templates`, `DELETE /api/messaging/templates/{code}/{language}`
- `GET|POST /api/messaging/campaigns`, `POST /api/messaging/campaigns/{id}/cancel`, `GET /api/messaging/campaigns/options`
- `POST /api/messaging/test` (super admin) queue one test message
- `DELETE /api/payments/{id}/fine` remove a fine from an unpaid payment
- Existing: `GET/PUT /api/settings` (PUT is super admin), `GET /api/dashboard` (now with fine and pending-member totals)

## Scheduler flow
1. Every minute: if the reminder time (Settings, default 09:00, zone Asia/Kolkata) has passed today and no run exists for today, run the daily plan. A server that was off at 09:00 still runs it when it starts.
2. Daily plan, in order: add fines, BC reminder (N days before), BC day reminder, due reminder (pending only), final reminder (pending only, with fine), and on the last day of the month the monthly report e-mail.
3. 00:01 every night: fines are added again (before the 00:05 job that locks old months).
4. Every minute: campaigns whose time has come are expanded into messages.
5. The winner message is not on a schedule: saving the winner publishes an event and the message to every active member is queued right after the commit.

## Notification flow
Producer (planner, winner event, campaign, report) → `MessageEnqueueService` (checks channel on, provider configured, contact valid; renders the template in the member's language, falling back to the default language then English; dedupe key prevents repeats) → row `QUEUED` in `message_log` → `MessageDispatcher` (own threads, batches of 50, 8 workers) → `ChannelSender` of the channel/provider → `SENT`, or on failure: retry after 1, 3, 9 minutes (up to the Retry count setting, default 3), then `FAILED`. Errors that can never work (invalid number, rejected login) fail at once. A crash while sending is recovered after 10 minutes.

## Adding a provider or channel
Write one `@Component` implementing `ChannelSender` (channel, providerId, isConfigured, send). It appears in the provider list automatically. A new channel (SMS, Telegram, push) is one new value in `Channel` plus one sender; the planner, templates and history do not change.

## WhatsApp integration
1. Choose the provider in Settings > Channels.
2. Put its keys in `.env` (see below) and restart the backend.
3. Messages > Dashboard shows "WhatsApp is ready". Super admin: "Send a test message".
4. Meta WhatsApp Cloud API: business reminders sent outside a 24-hour customer conversation must use a template approved by Meta. This version sends plain text messages, which Meta delivers only inside that window. For production on Meta, either use a provider that sends approved templates, or extend `MetaWhatsAppSender` to send `type=template` for your approved template names.
5. The four provider requests were written from each provider's public API documentation and have not been run against live accounts. Test each one with the test message before relying on it.

## E-mail integration
Set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` (Gmail: host smtp.gmail.com, port 587, an app password). Messages go out as plain text plus an HTML part built from `templates/email/layout.html`. For a local SMTP catcher without login set `MAIL_AUTH=false` and `MAIL_STARTTLS=false`.

## Environment variables
`META_WA_PHONE_NUMBER_ID`, `META_WA_ACCESS_TOKEN`, `META_WA_API_VERSION`; `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_WHATSAPP_FROM`; `INTERAKT_API_KEY`; `GUPSHUP_API_KEY`, `GUPSHUP_SOURCE`, `GUPSHUP_APP_NAME`; `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, `MAIL_AUTH`, `MAIL_STARTTLS`; `MESSAGING_WORKERS` (8), `MESSAGING_BATCH_SIZE` (50). Keys are read only from the environment, never stored in the database and never returned by the API.

## Run
```
cd backend
mvn clean verify
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
cd ../frontend
npm.cmd install
npm.cmd run build
```

## Test it
1. Settings: set the reminder time a few minutes ahead, enable the channel, save.
2. Messages > Send a test message to your own number or e-mail; it should show Sent in the history.
3. Add a member with a phone and e-mail, create a BC whose BC date is tomorrow: at the reminder time a "BC reminder" row appears for every member.
4. Set a due date in the past with one pending payment: after 00:01 (or restart) the payment shows "incl. fine", the dashboard Fine pending rises, the Excel month file shows the Fine column.
5. Choose a winner: every member gets the winner message at once. Remove a provider key: messages go to retry (1, 3, 9 minutes), then Failed; use Retry after fixing it.
6. `mvn verify` runs the unit tests for templates, the fine rule and e-mail layout.

## Production notes
- Run one backend instance (the dispatcher and scheduler assume it). Use HTTPS and `COOKIE_SECURE=true`.
- Keep `.env` out of git. Back up the database (the history and fines live there). Phone numbers and e-mail addresses appear only in endpoints that need an admin login.
- Fines are added once per payment at 00:01 and when the daily plan runs; changing the fine amount later does not change fines already added. Use "Remove the fine" on a payment to waive one.
- Greeting scheduling covers festivals and also Birthday and Anniversary as admin-scheduled greetings; members do not have birth or anniversary dates stored, so these are not sent automatically per person.
- Delivered status is reserved for provider delivery receipts (webhooks); until a webhook is added, accepted messages show as Sent.
