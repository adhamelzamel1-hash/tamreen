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
- **Backup** — export/import a single file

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
