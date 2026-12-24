# Catch — design notes

Catch is a private, single-user notes + tasks app for an ADHD brain. The design goal is not "productivity". It is **lower activation energy**: one obvious next action per screen, no backlog shaming, no red alerts, and enough warmth that opening the app feels like picking up a quiet notebook.

## Design references

Studied through the **inspo** MCP (real production sites + autopsies):

| Reference | What we took |
|---|---|
| **Mem** (`mem-ai`) | Warm off-white paper `#faf8f5`, near-black ink, generous negative space, calm large sans display. |
| **Alma** (`alma-food`) | Deep moss/sage as the anchoring colour, soft rounded cards on cream, editorial serif display with clean grotesk body, "fits in your pocket" warmth. |
| **flomo** (`flomoapp-com`) | The green "capture first, meaning later" clarity; one accent colour used purposefully. |
| **Headspace** mobile capture | Soft rounded forms and a friendly, non-clinical tone. |

Subframe MCP is configured at `https://mcp.subframe.com/mcp` and is awaiting OAuth sign-in via `/mcps`. Once connected it will be used for a second-pass page/component design review.

## Visual direction

**Working name:** Catch — *"Your thoughts, caught and brought back."*

**Mood:** quiet paper notebook, morning light, moss green, a little editorial.

**Colour tokens** (`ui/theme/Color.kt`)

| Token | Hex | Use |
|---|---|---|
| Paper | `#FAF7F1` | App background |
| PaperDeep | `#F2EDE3` | Inset fields, segmented tracks, quiet surfaces |
| Card | `#FFFDF9` | Primary cards |
| Ink | `#1F2922` | Primary text |
| InkSoft | `#46534A` | Body copy |
| Muted | `#7A857C` | Metadata, hints |
| Moss | `#3F6149` | Primary action, active nav, checks |
| MossDark | `#2D4A37` | Pressed / deep accent |
| MossSoft | `#DCE7D9` | Selected nav pill, soft actions |
| Sage | `#E9EDDF` | Quiet highlight cards, icon wells |
| Lime | `#DCE8A8` | One warm "today" spark; never a background for long text |
| Terracotta | `#BE6A45` | Voice tag only; warm, not alarming |
| Line | `#E6DFD3` | Hairline borders |
| Error | `#A14B3F` | Destructive confirmation only (no bright red anywhere) |

No red is used for overdue tasks, counts, or reminders. Overdue work is "Still here" in sage.

**Type**

- Display / editorial headings: **Fraunces** (variable; `wght`, `opsz`, `SOFT`, `WONK`). Used for greetings, note titles, screen titles.
- UI / body: **Manrope** (variable). Used for labels, body, buttons.
- Scale lives in `ui/theme/Type.kt`: 46/38/32 serif display, 21–28 serif section, 16 body, 11–13 labels. Tight tracking on display, +0.4sp on small all-caps labels.
- No all-caps paragraphs. Labels are short.

**Shape & spacing**

- Corner radii: cards 26–28dp, inputs 20–24dp, sheets 30dp top corners, pills 50%.
- Screen gutter 22dp. Vertical rhythm 14–18dp. Cards have 16–18dp internal padding.
- One strong action per sheet, always a moss pill, 54dp minimum height.
- Bottom navigation: Today, Inbox, **[+ capture]**, Tasks, Search. The center button is the only raised, high-contrast control.

**Motion**

- Only functional motion: 180ms colour/scale on the check, a small chevron rotation on "Still here", default sheet slide. No bouncing, no confetti, no streak animation.
- Reduced-motion-safe by default because nothing depends on motion to be understood.

**Accessibility**

- Minimum 48dp touch targets for checkboxes and icon buttons.
- Checkboxes expose `Role.Checkbox` + "Done / Not done" state descriptions.
- Bottom tabs expose tab semantics; capture button has a spoken label.
- Dynamic type enabled; text wraps instead of clipping where possible.
- Light theme only for now, high contrast (Ink on Paper ≈ 13:1).
- No colour-only status; text and icons reinforce every state.

## Voice

Warm and plain. It should sound like a person who lives with the same kind of brain, not a productivity coach. No "squirrel", no "you failed", no "streak lost".

Examples:

- Empty Today: "Nothing here yet."
- After a completion: "Done. It's off your list."
- Overdue section: "2 things can wait a little longer."
- Inbox footer: "You don't have to clear this."
- Task editor: "Keep it small enough to start."
- Settings: "If Catch starts to feel like another job, turn a feature off."
- Timer finished: "That's 5 minutes you gave it."
- Capture helper: "Type it or say it. You can tidy it later."

The v0.3 copy pass applied the `x-humanizer` skill's scrub rules to interface copy: remove negative parallelism ("No title. No folder. Just catch it."), stacked triads ("No projects. No backlog score. Just the next things."), forced staccato pairs ("You showed up. That counts."), and repeated slogan words like "gentle" and "quiet". One natural list of concrete things is fine; a pattern is not.

## Screen inventory

1. **Today** — date + greeting, brain-dump entry, Today's three card, Also today, collapsible "Still here", resurfaced note, footer "That's enough for today."
2. **Inbox** — all unarchived notes as calm cards with source tag, attachment indicator, date.
3. **Tasks** — Open / Done segmented tabs; groups: Still here, Today, Upcoming, Anytime; add task FAB.
4. **Search** — "Find it" with a pill search field, recent notes when empty, notes + tasks results.
5. **Note detail** — source + date, serif title, body, playable audio / image previews, linked next steps, edit, archive/restore, delete with confirmation.
6. **Capture sheet** — "What's on your mind?", text + voice typing + photo, Just a note / Note + task, When (Today/Tomorrow/No date), Remind me toggle.
7. **Task editor sheet** — title, detail, when (No date / Today / Tomorrow / Pick date), reminder switch + quick times + custom time picker, repeat, pick for today, delete with confirmation.
8. **Focus picker sheet** — pick up to three for today: "Choose up to three. You can swap them any time."
9. **Settings** — notification + exact alarm permissions, quiet hours, ways to catch, backup export/restore, example day, clear everything, about.

## Assistant phase (v0.2)

The assistant follows the same rules rather than introducing a new visual language:

- **Settings → Smart assistant** is a quiet sage-tinted card: moss switches, standard outlined fields, a single moss "Save assistant" pill. The API key field uses password masking and says "Saved — leave blank to keep" once a key exists. No "AI magic" gradients or chat bubbles.
- **Note detail** shows assistant output as a soft sage "In a line" card with serif gist + lime label tags, then the user's own raw text in plain ink. The raw capture always comes from the user; the assistant layer is visibly supplemental.
- **Working state** is a soft lime card with a small spinner and "You can leave this screen. It'll keep going." No blocking dialogs.
- **Error state** is warm terracotta, not red: "Couldn't tidy this one." plus the reason and one "Try again" pill.
- **Offer state** for notes not yet tidied is a dotted/quiet card: "Let the assistant tidy this note" with one "Tidy with AI" action and a plain explanation of what will happen.
- **Break it down** in the task editor is a small sage pill that fills the detail field with a "Small steps:" numbered list. The user can edit every line, and the sheet grows up to 8 lines instead of hiding steps behind a scroll.

Privacy is part of the visual language too: the Settings card explains exactly what leaves the phone, the note footer changes to "The assistant only sees notes you send it", and assistant settings are explicitly outside backups.

## v0.3: starting, waiting, and home-screen presence

- **Start for 5 minutes** is a rounded sheet with one large ring (moss progress on a sage track) and the task title beneath it. Duration pills 2 / 5 / 10 sit above the ring; Pause is the one moss pill, with plain text actions below for Mark task done / Stop timer. Finished copy is "That's 5 minutes you gave it." with "You can stop whenever you need to." No confetti, no red, no penalty.
- **Waiting on** reuses the standard task editor card style: an optional “Who or what?” field expands inside a lime-tinted card. The date section relabels to FOLLOW UP and the reminder title becomes “Remind me to follow up”. In Tasks, waiting items sit under a separate WAITING ON heading with an hourglass meta line, so they never mix with things you can do right now.
- **Today’s three widget** mirrors the Today card: paper background, serif heading, empty check circles, bold task titles, soft metadata. A tap on the circle completes; a tap on the row opens the task; the empty state is a calm invitation rather than three empty checkboxes in the preview.

## v0.4: trust, voice, and the rest of the day

- **Voice note** is the primary mic button in capture: sage circle while idle, moss with a stop square while recording, a sage “Recording · 0:12” chip and plain “Tap the square to stop” helper. Voice typing moves to a small pill beside Add photo. An attached recording gets its own sage chip with a remove button.
- **Keep private** is a single calm card below the note title: lock in a sage circle, plain description, moss switch. On, it becomes lime-tinted with “The assistant won’t read, transcribe, or tidy it.” A Private tag appears alongside the source.
- **Text from photo** uses the same paper-deep transcript-style card with a TEXT FROM PHOTO label; on-device OCR also seeds the title and Inbox preview when the note had no body text.
- **Daily rhythm** and **Calendar** live as separate Settings sections with plain switches and the same QuietHoursRow time picker. Calendar uses an Allow pill and an On tag, never a toggle that pretends to control system permission.
- **Backup encryption** is an optional passphrase in the existing export/restore dialogs; “No encryption” is still one tap away. Google Keep import is a second outlined button under Restore.
- **Snooze shortcuts** are plain chips (“Not today”, “This weekend”) under the task action pills; completion and archive undo use the existing dark snackbar with a single Undo action.

## What not to do

- Do not add streak counters, scores, red badges, or "inbox zero" language.
- Do not require tags, folders, projects, or titles at capture time.
- Do not interrupt with upsells or marketing.
- Do not auto-send, auto-share, or auto-create calendar events.
- Do not claim to treat or diagnose ADHD.
