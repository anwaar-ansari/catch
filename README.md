# Catch

A private, local-first Android app for catching notes and turning the important ones into gentle next steps. Built for one person, with ADHD-friendly defaults: no account, no cloud, no folders, no red badges, no streak shame.

Working title: **Catch**.

## What works now (v0.1)

- **Android app** in Kotlin + Jetpack Compose (Material 3), min SDK 26, target/compile SDK 36.
- **Capture sheet** with text, voice typing via Android's system recognizer, photo attachment, "Just a note" or "Note + task", quick Today/Tomorrow date and optional reminder.
- **WhatsApp / Android share target**: share a message, image, or audio file from WhatsApp (or any app) into Catch. It copies the content locally, shows "Saved to Catch", and returns you to WhatsApp. No WhatsApp bot, no ban risk.
- **Home-screen widget** with Type / Talk / Photo and a **Quick Settings tile**.
- **Today** with the "Today's three" focus card, Also today, a collapsed "Still here" section for older tasks, and one resurfaced note. No red overdue styling.
- **Inbox** with all active notes, source tags, attachment indicators.
- **Tasks** grouped into Still here / Today / Upcoming / Anytime, plus Done tab.
- **Local reminders** using AlarmManager + notification actions (Done / Snooze 1h / Tomorrow), exact-alarm handling, boot rescheduling, and quiet hours.
- **Note detail** with raw text, inline image previews, audio playback for shared voice notes, linked tasks, edit, archive/restore, delete.
- **Search** across note titles, note bodies (SQLite FTS4 with prefix matching + stop-word cleanup), and task titles.
- **Task editor** with date picker, custom reminder time, recurrence (daily / weekdays / weekly; completing a repeating task creates the next one), and "Pick for today".
- **Backup**: export/restore a single zip containing `backup.json` + attachments. Restore replaces local data.
- **Local-only privacy**: app sandbox storage, no network code yet, no analytics, `allowBackup=false` so Android cloud backup does not silently copy notes.

## Deliberate limits in this first build

- **No AI yet.** Transcription, tidy summaries, commitment extraction, and "break it down" are the next phase (v0.2). Until then, WhatsApp voice notes are saved and playable, not transcribed. In-app voice typing uses the system recognizer.
- **One phone only.** No sync, no backend, no account.
- **Share-from-WhatsApp voice notes depends on WhatsApp exposing an audio file to Android's share sheet.** Text, photos, and documents are reliable. Test with your WhatsApp version; if a voice note arrives as an unreadable file, use in-app voice typing/recording instead.
- **Task editor recurrence + reminder behavior**: after a reminder fires, the reminder time is cleared (so it does not re-fire after reboot); the due date remains. Repeating tasks create a fresh open copy when completed.
- **No Play Store packaging** yet; this is a personal sideload build.

## Project layout

```
Catch/
  app/src/main/java/com/anwaa/catchapp/
    CatchApp.kt                 Application: DB, prefs, repository, notification channels
    MainActivity.kt             Single-activity Compose host + intent extras for widget/tile/notifications
    data/                       Room entities, DAOs, database, repository, prefs, attachments, backup
    reminders/                  AlarmManager scheduler, broadcast receivers, notifications
    capture/                    Android share target + capture mode constants
    widget/                     AppWidgetProvider + Quick Settings TileService
    ui/                         CatchRoot navigation, CatchViewModel, components, screens, theme
    util/                       Time, recurrence, quiet hours, search query, title helpers
  app/src/main/res/             Fonts, icons, widget layout, themes, strings
  app/src/test/                 Unit tests for dates, recurrence, quiet hours, search
  DESIGN.md                     Inspo study, palette, type, voice, screen inventory
```

## Build & install

Requirements: JDK 17+, Android SDK platform 36 + build-tools (set in `local.properties`).

```powershell
cd C:\Users\anwaa\Catch
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The APK is copied to `dist\Catch-0.1.0-debug.apk` for convenience. It is debug-signed, which is fine for personal sideloading.

Unit tests and lint:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Current verification: 12 unit tests pass, Android Lint passes, the APK builds and installs on an Android 36 (API 36) emulator, and these flows were exercised on-device: first-run empty state, example day, Today's three, complete-from-notification, capture note, capture note+task with reminder, notification permission prompt, exact-time reminder firing, shared-text capture through the share target, Tasks, Search, note detail, and Settings.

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

## Using it with WhatsApp

1. Build and install the APK.
2. Open WhatsApp, long-press a message → **Share** → **Catch**. (For a voice note or photo, use Share/Forward → Share → Catch.)
3. Catch copies the content locally and returns you to WhatsApp. Open Catch to see it in Inbox.
4. For quick thoughts, add the **Catch widget** (long-press home screen → Widgets → Catch) or the **Catch** Quick Settings tile.
5. In Settings, allow notifications and exact alarms if you want reminders to arrive on time.

## Data & privacy

- Database: `filesDir/databases/catch.db` (Room/SQLite, WAL). Attachments: `filesDir/attachments/`.
- Backups are portable zips you choose the location for. There is no automatic cloud sync. If you want off-device copies, save backups to a folder synced by Google Drive/OneDrive/Syncthing.
- Deletion removes DB rows and attachment files. Shared content is copied before the temporary share permission expires.
- No internet permission is declared in `AndroidManifest.xml`; adding AI in v0.2 will introduce network access and should be paired with an explicit privacy switch.

## Next phase (v0.2) — AI layer

1. Add a **Settings → Assistant** section for an API key stored in Android Keystore-backed storage, or an on-device Whisper model.
2. Transcribe shared audio + in-app recordings in a WorkManager job, storing transcript separately from raw audio.
3. Add a structured-output extraction pass: title, two-line gist, explicit task candidates, dates. Only auto-create a task when the commitment is explicit and high-confidence; otherwise leave suggestions in the note.
4. Search transcripts via FTS; add "Break it down" on a task (three tiny steps).
5. Add a daily digest notification (optional) and a read-only calendar context later.

The core rule stays: **AI suggests, the user decides, and raw capture is never overwritten.**

## MCP setup note

- `inspo` MCP is connected at `https://inspomcp.dev/api/mcp`; the design study in `DESIGN.md` comes from its Mem, Alma, and flomo references.
- `subframe` MCP is configured at `https://mcp.subframe.com/mcp`. It requires OAuth sign-in in OpenCode (`/mcps` → subframe → sign in) before its tools become available. Once signed in, it can be used to create/design pages or components for a second-pass visual review.
