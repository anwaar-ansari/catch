# Catch

A private, local-first Android app for catching notes and turning the important ones into gentle next steps. Built for one person, with ADHD-friendly defaults: no account, no folders, no red badges, no streak shame.

Working title: **Catch**. Current version: **0.3.0**.

## What works now (v0.3)

- **Android app** in Kotlin + Jetpack Compose (Material 3), min SDK 26, target/compile SDK 36.
- **Capture sheet** with text, voice typing via Android's system recognizer, photo attachment, "Just a note" or "Note + task", quick Today/Tomorrow date and optional reminder.
- **WhatsApp / Android share target**: share a message, image, or audio file from WhatsApp (or any app) into Catch. It copies the content locally, shows "Saved to Catch", and returns you to WhatsApp. No WhatsApp bot, no ban risk.
- **Home-screen widgets**:
  - Capture widget with Type / Talk / Photo, plus a **Quick Settings tile**.
  - **Today’s three widget** (`Catch · Today’s three`): shows up to three chosen tasks with one-tap check-off; tap a task row to open it in Catch; updates automatically when tasks change. Empty state opens Catch to choose.
- **Today** with the "Today's three" focus card, Also today, a collapsed "Still here" section for older tasks, and one resurfaced note. No red overdue styling.
- **Focus timer (new in 0.3)**: on any open task tap **Start for 5 minutes**. The sheet offers 2 / 5 / 10 minute durations, a gentle countdown ring, pause/resume, a haptic finished state (“You showed up. That counts.”), Keep going, Mark task done, and Stop timer / Stop here. No streaks, no score, stopping early is always allowed.
- **Waiting on follow-ups (new in 0.3)**: flip **Waiting on someone?** in a task to move it out of Today’s three, the focus picker, and the Today widget. Add an optional “Who or what?” label (e.g. “Sam · budget numbers”). The normal date and reminder fields become the follow-up date and check-in nudge. Waiting items live under **WAITING ON** on the Tasks tab; if the follow-up date arrives they also show in **Also today** / **Still here** on Today. Their notification is prefixed “Follow up ·” and mentions who you’re checking in with.
- **Inbox** with all active notes, source tags, attachment indicators, and a "Tidying…" marker while the assistant works.
- **Tasks** grouped into Still here / Today / Upcoming / Anytime, plus Done tab.
- **Local reminders** using AlarmManager + notification actions (Done / Snooze 1h / Tomorrow), exact-alarm handling, boot rescheduling, and quiet hours.
- **Note detail** with raw text, an assistant gist + labels, transcript, inline image previews, audio playback for shared voice notes, linked tasks, edit, archive/restore, delete.
- **Search** across note titles and bodies (SQLite FTS4 with prefix matching + stop-word cleanup) plus transcript, gist, labels, and task titles.
- **Task editor** with date picker, custom reminder time, recurrence (daily / weekdays / weekly; completing a repeating task creates the next one), "Pick for today", and **Break it down into tiny steps** when the assistant is enabled.
- **Smart assistant (new in 0.2)**:
  - Bring your own OpenAI-compatible provider. Defaults: `https://api.openai.com/v1`, tidy-up model `gpt-4o-mini`, transcription model `whisper-1`. Base URL, API key, and both model names are editable in Settings.
  - The API key is encrypted with an Android Keystore key and stored only on the device. The key is never part of backups.
  - **Tidy new captures**: new notes and audio get a background WorkManager job. Audio is transcribed, then a structured pass produces a short title, gist, up to 3 labels, and explicit task candidates.
  - **Conservative task creation**: a task is auto-created only when the model marks the action as the user's own commitment (`explicit: true`) with confidence ≥ 0.7. Duplicates against tasks already linked to the note are skipped. Vague ideas are left in the note.
  - **Break it down**: in the task editor, three tiny concrete steps are generated and appended to the detail field as a "Small steps" list. They stay editable.
  - Notes show a calm pending state, a readable error with "Try again", or the finished gist card with a "Tidy again" option. The user's own title/body and audio are never overwritten.
  - If the assistant is off or no key is configured, every other feature works unchanged and no network request is made.
- **Backup**: export/restore a single zip containing `backup.json` (notes, tasks, AI fields, waiting-on fields, attachment metadata) + attachments. Restore replaces local data. Assistant settings stay device-local and are not part of the backup. Backup format v3 reads v1–v3.
- **Privacy defaults**: app sandbox storage, no Catch server, no analytics, `allowBackup=false`.

## Using the assistant

1. Open **Settings** (gear on Today) → **SMART ASSISTANT**.
2. Choose an OpenAI-compatible provider. For OpenAI, the defaults work once you paste an API key. For another provider, set its base URL (usually ending in `/v1`) and model names.
3. Paste the API key. Leave **Tidy new captures** on if you want new text notes and voice notes handled automatically, or turn it off to use AI only when you tap **Tidy with AI** on a note.
4. Tap **Save assistant**. The key is encrypted and the plaintext is cleared from the form.
5. Capture a note, or open an existing note and tap **Tidy with AI**. Open a task and tap **Break it down into tiny steps** for three small starting steps.

What gets sent: only the note text/transcript (or task title/details for Break it down) goes to the provider you configured, along with the current local date/time/timezone so relative dates resolve correctly. Audio is sent only when transcribing a voice note. There is no Catch backend in between.

If something fails, the note detail shows a short reason (bad key, missing model, rate limit, connection, and so on) with **Try again**. Nothing is retried silently against a costed provider.

## Deliberate limits in this build

- **Assistant needs a provider and API key.** I cannot supply a real key; local development and the on-device smoke test use `tools/mock_openai_server.py` (see below). The unit tests exercise the client against a MockWebServer, and the emulator flow was exercised against the mock.
- **OpenAI-compatible chat + audio APIs only.** Providers must accept `POST /chat/completions` with `response_format: {"type":"json_object"}` and `POST /audio/transcriptions` with multipart fields `file`, `model`, and `response_format`. No Anthropic-native, Gemini-native, or on-device Whisper adapter yet.
- **One phone only.** No sync, no backend, no account.
- **No OCR yet.** Photo-only captures are stored, but the assistant needs some text or a voice note to tidy them.
- **Share-from-WhatsApp voice notes depends on WhatsApp exposing an audio file to Android's share sheet.** Text, photos, and documents are reliable. Test with your WhatsApp version; if a voice note arrives as an unreadable file, use in-app voice typing/recording instead.
- **Task editor recurrence + reminder behavior**: after a reminder fires, the reminder time is cleared (so it does not re-fire after reboot); the due date remains. Repeating tasks create a fresh open copy when completed.
- **No Play Store packaging** yet; this is a personal sideload build. Debug builds allow cleartext HTTP only for `10.0.2.2`, `localhost`, and `127.0.0.1` so the emulator can reach the local mock; release builds keep cleartext blocked.

## Project layout

```
Catch/
  app/src/main/java/com/anwaa/catchapp/
    CatchApp.kt                 Application: DB, prefs, AI settings/client, repository, notification channels
    MainActivity.kt             Single-activity Compose host + intent extras for widget/tile/notifications
    ai/                         AiConfig, AiClient (OkHttp + structured JSON), settings, Keystore, WorkManager
    data/                       Room entities, DAOs, migrations, repository, prefs, attachments, backup
    reminders/                  AlarmManager scheduler, broadcast receivers, notifications
    capture/                    Android share target + capture mode constants
    widget/                     Capture + Today widgets, Quick Settings TileService
    ui/                         CatchRoot navigation, CatchViewModel, components, screens (incl. FocusTimerSheet), theme
    util/                       Time, recurrence, quiet hours, search query, title helpers
  app/src/debug/                Debug-only network security config for the local mock assistant
  app/src/main/res/             Fonts, icons, widget layout, themes, strings
  app/src/test/                 19 unit tests: dates/recurrence/quiet hours/search + AI parser/client
  tools/mock_openai_server.py   Local mock assistant for development (not used in production)
  DESIGN.md                     Inspo study, palette, type, voice, screen inventory
```

## Build & install

Requirements: JDK 17+, Android SDK platform 36 + build-tools (set in `local.properties`).

```powershell
cd C:\Users\anwaa\Catch
.\gradlew.bat :app:assembleDebug
adb install -r dist\Catch-0.3.0-debug.apk
```

The APK is copied to `dist\Catch-0.3.0-debug.apk`. It is debug-signed, which is fine for personal sideloading.

Unit tests and lint:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Current verification: **19 unit tests pass**, Android Lint passes, the APK builds and installs on an Android 36 emulator, and these flows were exercised on-device:

- v0.1: first-run empty state, example day, Today's three, complete-from-notification, capture note, capture note+task with reminder, notification permission prompt, exact-time reminder firing, shared-text capture through the share target, Tasks, Search, note detail, Settings.
- v0.2: Room migration 1 → 2 with existing data preserved; AI settings form saving an encrypted key (confirmed stored as Keystore ciphertext, never plaintext); auto-tidy through the local mock (Inbox title + gist updated, note detail shows gist/labels, raw body preserved); conservative auto-task creation (one explicit high-confidence task created; a low-confidence one skipped); and "Break it down into tiny steps" populating the task detail. Transcription is covered by unit tests against a multipart mock; it was not exercised with a real WhatsApp voice note on this emulator.
- v0.3: Room migration 2 → 3 with existing notes/tasks preserved; **Start for 5 minutes** opened on a task, switched to 2 min, paused/resumed, kept counting while the app was in the background, reached “You showed up. That counts.”, and “Mark task done” completed the task; **Today’s three widget** was added through the launcher widget picker, rendered the real focus tasks, one-tap check-off removed a task from the widget and database, and Open returned to Catch; **Waiting on** was enabled on a task with “the pension office”, saved, and appeared under WAITING ON with “Waiting on the pension office · follow up friday” and the waiting reminder wording. Not re-tested on-device in 0.3: the waiting task being due today on Today (covered by the same due-date query path as regular tasks), and backup round-trip.

### Testing the assistant with the local mock

```powershell
python tools\mock_openai_server.py
```

Then in an emulator debug build, set **Settings → Smart assistant**:

- Base URL: `http://10.0.2.2:8765/v1`
- API key: `test-key`
- Tidy-up model: `mock-chat`
- Transcription model: `mock-whisper`

The mock returns a fixed tidy-up/task result and a fixed transcript, so no real AI credits are used. It accepts any text and returns the same result; use it only to exercise the plumbing and UI.

## Screenshots

| | |
|---|---|
| ![Today](docs/screenshots/today.png) | ![Capture sheet](docs/screenshots/capture-sheet.png) |
| Today | Capture sheet |
| ![Inbox](docs/screenshots/inbox.png) | ![Tasks](docs/screenshots/tasks.png) |
| Inbox | Tasks |
| ![Task editor](docs/screenshots/task-editor.png) | ![Reminder](docs/screenshots/notification.png) |
| Task editor with quiet-hours-aware reminder | Gentle reminder with Done / Snooze / Tomorrow |
| ![Search](docs/screenshots/search.png) | ![Note detail](docs/screenshots/note-detail.png) |
| Search across notes + tasks | Note detail with linked next step |
| ![Settings](docs/screenshots/settings.png) | ![Empty state](docs/screenshots/empty-today.png) |
| Settings | First-run empty state |
| ![Focus timer](docs/screenshots/focus-timer.png) | ![Today widget](docs/screenshots/today-widget.png) |
| Start for 5 minutes (2-minute ring shown) | Today’s three home-screen widget |
| ![Waiting on](docs/screenshots/waiting-on.png) | ![Focus finished](docs/screenshots/focus-finished.png) |
| Waiting on follow-ups in Tasks | Timer finished — no streak, no score |

Assistant phase screenshots are in `docs/screenshots/ai-settings.png`, `ai-note.png`, and `ai-task.png`.

## Using it with WhatsApp

1. Build and install the APK.
2. Open WhatsApp, long-press a message → **Share** → **Catch**. (For a voice note or photo, use Share/Forward → Share → Catch.)
3. Catch copies the content locally and returns you to WhatsApp. Open Catch to see it in Inbox. If the assistant is on, a "Tidying…" tag appears until the background job finishes.
4. For quick thoughts, add the **Catch widget** (long-press home screen → Widgets → Catch) or the **Catch** Quick Settings tile.
5. In Settings, allow notifications and exact alarms if you want reminders to arrive on time.

## Data & privacy

- Database: `filesDir/databases/catch.db` (Room/SQLite, WAL, schema v2). Attachments: `filesDir/attachments/`.
- Backups are portable zips you choose the location for. There is no automatic cloud sync. If you want off-device copies, save backups to a folder synced by Google Drive/OneDrive/Syncthing.
- Deletion removes DB rows and attachment files. Shared content is copied before the temporary share permission expires.
- Assistant settings live in `shared_prefs/catch_ai.xml`; the API key is stored only as an Android Keystore AES-GCM ciphertext. Backups do not include assistant settings or the key.
- The app declares `INTERNET` solely for calls to the provider you configure. When the assistant is off, or for notes you never send to it, there are no network requests.
- A note's raw capture, transcript, and audio are kept; assistant output lives in separate columns and can be regenerated.

## Later (not in 0.2)

1. On-device transcription/LLM options for a fully offline assistant.
2. Daily digest notification and read-only calendar context.
3. Photo OCR for whiteboard/handwritten captures.
4. Share sheet target for the PC companion, if a second device is ever needed.
5. Optional "keep this note private" flag that blocks AI even when auto-tidy is on.

The core rule stays: **AI suggests, the user decides, and raw capture is never overwritten.**

## MCP setup note

- `inspo` MCP is connected at `https://inspomcp.dev/api/mcp`; the design study in `DESIGN.md` comes from its Mem, Alma, and flomo references. The v0.2 assistant screens follow the same tokens and patterns.
- `subframe` MCP is configured at `https://mcp.subframe.com/mcp` and still shows **needs authentication** in `opencode mcp list`. It requires OAuth sign-in in OpenCode (`/mcps` → subframe → sign in) before its tools become available. Once signed in, it can be used to create/design pages or components for a second-pass visual review.
