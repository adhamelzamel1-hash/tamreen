# تمرين — Tamreen

Offline personal gym tracker for Android. Kotlin + Jetpack Compose, single user, no account,
no cloud, no ads, no analytics — everything lives in a local SQLite database on the phone.

Interface is Egyptian Arabic, RTL, dark theme, big tap targets, works in airplane mode.

## What it does

- **Home** — today's workout from the A→B→C→D rotation, week streak, bodyweight mini-chart, protein ring
- **Workout** — set-by-set logging, prefilled from your last session, progressive-overload hint (+2.5 kg),
  rest timer (90 s compound / 60 s isolation, adjustable, sound + vibration), finish summary with duration,
  volume and PRs
- **Animated exercise guides** — every movement draws as a looping vector rep (range of motion), plus
  start/end poses, target muscles on a body diagram, the equipment drawn, setup line, form cues,
  common mistakes and breathing
- **Equipment variants** — one-tap swap mid-workout without losing logged sets (barbell ↔ dumbbell ↔
  Smith ↔ machine ↔ cable, squat ↔ hack ↔ leg press, …). History and PRs are tracked per variant.
  "Machine busy?" suggests an alternative for the same muscle
- **Bodyweight log** — 7-day average chart, optional waist
- **Protein tracker** — quick-add foods and custom entries against a daily target, with history
- **History** — calendar of sessions and a per-exercise top-set chart
- **Progress photos** — stored locally, side-by-side compare
- **Reminders** — optional workout-day and weigh-in notifications
- **Backup** — export/import a single file, with an automatic pre-restore copy you can undo
- **Update button** — Settings checks the GitHub release channel, downloads the APK, verifies its
  sha256 against the published digest, then hands it to the installer. Tested by running an older
  build forward: check → download → hash match → install, with the database untouched.

## Screenshots

Captured on the phone (Samsung, 1440×3200, dark theme, RTL):

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/workout-tab.png" width="200" alt="Workout tab"><br><sub>Today's day from the<br>A→B→C→D rotation</sub></td>
    <td align="center"><img src="docs/screenshots/session-variants.png" width="200" alt="Session with equipment swap"><br><sub>Live session — one-tap<br>variant swap, «الجهاز مشغول؟»</sub></td>
    <td align="center"><img src="docs/screenshots/guide-front.png" width="200" alt="Exercise guide, front view"><br><sub>Animated guide: poses,<br>rep loop, muscles up front</sub></td>
    <td align="center"><img src="docs/screenshots/guide-back.png" width="200" alt="Exercise guide, back view"><br><sub>Back-oriented movements<br>draw from behind</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/library.png" width="200" alt="Exercise library"><br><sub>Library filtered<br>by equipment</sub></td>
    <td align="center"><img src="docs/screenshots/finish-guard.png" width="200" alt="Finish guard"><br><sub>Guard when nothing<br>has been logged yet</sub></td>
    <td align="center"><img src="docs/screenshots/backup-update.png" width="200" alt="Backup and update"><br><sub>Restore result and the<br>GitHub update channel</sub></td>
  </tr>
</table>

## Download

Latest signed release: [releases/latest](https://github.com/adhamelzamel1-hash/tamreen/releases/latest)
(`Tamreen-<version>.apk`). Package name `com.adham.tamreen`, minSdk 26. Install over an existing
version keeps all history — the database migrations are additive.

## What changed in 1.2

The visual round — artwork, icons and the workout card. No behaviour change and no schema change:
`DB_VERSION` is still 4, and the mechanics, PR logic, protein maths, backup and the updater code paths
were not touched, so an upgrade over 1.0/1.1 keeps every logged set.

- **Exercise drawings rebuilt.** The figure now has a filled torso, thick capsule limbs with rounded
  joints, a head with a hair cap, sportswear colours and a soft ground shadow. It is drawn on top of the
  *same* pose strings and the same start/end blend, so the range of motion, the loop timing and the
  muscle map are unchanged.
- **Equipment is recognizable per type.** Barbell (bar, two plate sizes, collars), dumbbells (handle,
  hex heads), EZ bar (cambered grips), cable station (frame, pulley, cable running to a rope, a straight
  bar or D-handles), Smith machine (vertical rails with hook notches), leg press and hack squat (sled,
  angled platform, shoulder pads), press machines (seat, press arms, weight stack with the selected
  plate highlighted), lat pulldown (seat, thigh pad, wide bar), seated row (chest pad), leg
  extension/curl (padded roller arm), calf benches, preacher bench, flat/incline bench with the angle
  visible. Artwork stays code-drawn: no image assets, no new dependencies.
- **Emoji are gone from the interface.** Tabs, buttons, badges, section headers and empty states use the
  hand-drawn vector set in `Icons.kt`, tinted from the theme with one stroke weight. The only emoji left
  anywhere is inside one system notification *title*, where a composable icon cannot be drawn.
- **Calmer workout card.** Primary row = thumbnail + name + target sets×reps + one big log button that
  aims at the next empty set. Set chips grew to 104×72 dp with a filled green done state and a check
  badge. Secondary actions (guide, equipment swap, machine busy) sit in a quiet icon strip under the
  chips, and the last-session line is dimmed to 11 sp instead of competing with the name.
- **Steppers and rest timer.** The ±/− keys are drawn glyphs in 70 dp pads with a 30 sp value, and the
  rest bar became an amber band with an 84 dp ring and a 23 sp countdown, readable from arm's length.

## What changed in 1.1

The fix round — no new screens:

- Rest countdown runs in a foreground service, so it survives leaving the workout screen and locking
  the phone; the shade notification shows the remaining time with a **stop** button, the end alert has
  a **silence** button, and ±15 s moves the end moment instead of restarting the full duration.
- Android Back pops one step (sub-pages and sheets) instead of quitting.
- Finishing a session with zero logged sets asks first: «لسه ما سجلتش أي مجموعة — تخلص برضه؟».
- «بدل مكان …» only appears when the exercise really sits on a different equipment variant (variant ids).
- Muscle map gained a side-delt spot and a real back view; back-oriented guides now draw from behind.
- Arabic copy pass (تجديف، ماكينة، الترايسبس، حزام المقاومة، صدر فراخ …) and proofread guide cues.
- Restore validates the backup first (schema, `user_version`, `quick_check`), snapshots the current
  database before swapping, rebases photo paths, and offers **تراجع عن الرجوع** to put the old data back.
- Deleting a program exercise archives it instead; permanent delete lives in the archived list.
- Per-day exercise reorder fixed, and new exercises append after the last row of *that* day.
- Logging a set on another variant no longer overwrites the other one silently, and «أفضل» excludes
  the set you are logging right now.
- Content seeding is idempotent on app upgrade (version stamp in `profile`), and the unused CAMERA
  permission is gone.

## Network

The app is offline-first. `INTERNET` exists for one moment only: the update button in Settings. No
telemetry, no analytics, no account, no data leaves the phone otherwise, and the workout, history,
photos and backup all work in airplane mode.

## Build

Requires JDK 17+ and an Android SDK with API 36.

```
./gradlew :app:assembleRelease
```

Release signing reads `keystore.properties` in the project root, which is **not** committed:

```properties
storeFile=keystore/tamreen.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file the build still works, it just isn't signed with the release key.

## Data model

Plain `SQLiteOpenHelper` with hand-written SQL and additive column migrations — no Room, no ORM.
Program exercises are *slots*; interchangeable equipment lives in a `variant` table and every logged set
stores the variant it was performed on.

Exercise artwork is parametric: each exercise holds two joint poses and two equipment specs, and the
animation is a timed blend between them, so there are no image assets in the APK at all.
