# DogFeed — agent instructions

Native Android dog-feeding reminder app. Kotlin, Jetpack Compose + Material 3,
single `:app` module, Gradle Kotlin DSL with a version catalog.

## Source of truth

- Design + phase plan: `/Users/claude-code/Documents/dogfeed-mockups/`
  - `IMPLEMENTATION_PLAN.md` — locked stack and phases T0.1–T4.x; follow its task order
  - `00_overview.png` … `04_pets.png` — screen mockups; `gen_mockups.py` — their generator
  - Mockup palette (exact): primary `#7C5800`, primaryContainer `#FFDFA6`,
    secondaryContainer `#FFDDB7`, surface `#FFFBF3`, outline `#85745A`, error `#BA1A1A`

## Current state (verified on emulator)

Phase 0 is complete and was verified running:

- T0.1 scaffold/build config
- T0.2 theme: `ui/theme/` — mockup color tokens (light exact, dark derived;
  T4.1 owns the real dark pass), shapes, M3 type scale, `FeedStatus` palette
  via `LocalDogFeedStatusColors` CompositionLocal
- T0.3 component library: `ui/components/` — `SectionCard`, `StatusPill`,
  `DayChip`/`FilterChipRow`, `PawIcon`, `CountdownRing`, `DogFeedNavScaffold`,
  `EmptyState`/`ErrorState`; plus `ui/storybook/StorybookScreen.kt` (dev
  reference, not routed — real screens replace it in Phase 3)
- T0.4 Hilt + navigation: `DogFeedApplication`, `di/` module skeletons
  (DatabaseModule→T1.1, RepositoryModule→T1.2, SchedulerModule→T2.2),
  `ui/navigation/` routes + NavHost, placeholder screens in
  `ui/{home,pets,history,settings,editor}/` (replaced in Phase 3)

- T1.1 (branch `t1.1-room-schema`, pending review) Room data layer:
  `data/local/` — entities `Pet`, `FeedingSchedule`, `FeedingLog` (+ `FeedingStatus`
  FED/SKIPPED/LATE/MISSED, `FoodType` DRY/WET/RAW/TREATS enums; "Upcoming" stays
  derived), `DogFeedConverters` (LocalTime as seconds-since-midnight), DAO flows
  (today's timeline join, paged+filtered history via `PagingSource`, day-of-week-aware
  next-feed query), `DogFeedDatabase` v1 with schema JSON exported to `app/schemas/`
  (KSP `room.schemaLocation`), wired through `di/DatabaseModule`. Pet deletion
  cascades schedules+logs; schedule deletion keeps logs with null `scheduleId`.
  19 Robolectric DAO tests green (TZ pinned to UTC on the test task); app re-verified
  launching on DogFeed_Test.

- T1.2 (branch `t1.2-repositories`, pending review) Repositories + use cases:
  `data/repository/` — `PetRepository`, `ScheduleRepository`, `LogRepository`
  (interface + `Default*` impl over the T1.1 DAOs); `domain/` — use cases
  `ObserveTodayTimeline` (merges today's logs with enabled schedule occurrences,
  unlogged ones become derived UPCOMING rows), `ObserveNextFeed` (DAO picks the
  schedule, use case derives the occurrence datetime), `LogFeed` (quick-log an
  existing row or insert schedule-tied/ad-hoc logs), `ComputeStreak` (a day
  counts only if every log that day is FED; unfinished today doesn't break),
  `ToggleSchedule`, `UpsertSchedule`; pure `StreakCalculator` /
  `OnTimeCalculator` (on-time ratio excludes deliberate SKIPPED);
  `domain/ReminderScheduler` seam with a no-op binding that T2.2 replaces.
  Bound in `di/RepositoryModule`. Pure-JVM tests under `app/src/test/.../domain/`.

Next up: **Phase 1 / T1.3** — debug seed data (Bella + Max, schedules, a week
of logs), then Phase 2.

## Build and run

No Gradle wrapper yet — use the cached distribution:

```sh
GRADLE=/Users/claude-code/.gradle/wrapper/dists/gradle-9.7.1-bin/1w1c7tv4s851m17nbqdsro2tv/gradle-9.7.1/bin/gradle
cd /Users/claude-code/Documents/dogfeed && $GRADLE :app:assembleDebug
```

Emulator: use the **DogFeed_Test** AVD only (`~/Library/Android/sdk/emulator/emulator -avd DogFeed_Test`).
The machine's other AVDs (Pixel_10_Pro, Dj_Young_Me, MOBO_YF051D) hold the user's
own apps and data — never wipe, reset, or reinstall over them.

```sh
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB install -r app/build/outputs/apk/debug/app-debug.apk
$ADB logcat -c && $ADB shell am start -n com.example.dogfeed/.MainActivity
$ADB shell dumpsys activity activities | grep topResumedActivity   # confirm launched
$ADB logcat -d -s AndroidRuntime:F                                  # confirm no crash
$ADB shell uiautomator dump /sdcard/ui.xml && $ADB shell cat /sdcard/ui.xml  # verify UI text
$ADB exec-out screencap -p > screenshot.png                         # for the user to review
```

Note: uiautomator dumps omit FloatingActionButton nodes; verify FABs by tapping
their coordinates or pixel-scanning a screenshot, not by dump text alone.

## Toolchain quirks (do not "fix" these)

- AGP 9.5.3 compiles Kotlin built-in. **Never apply `org.jetbrains.kotlin.android`**
  — the build fails with "no longer required since AGP 9.0".
- `compileSdk = 37` + `compileSdkMinor = 1`: Compose BOM 2026.12.00 needs API 37.1.
- KSP `2.3.16` (KSP now versions independently of Kotlin), Hilt `2.61`,
  Navigation-Compose `2.10.2`.
- `gradle.properties` pins `org.gradle.java.home` to the Android Studio JBR —
  machine-specific; revisit before CI or cloud machines.
- Application/package is still `com.example.dogfeed` (rename pending, see below).

## Workflow rule (user-mandated — follow for every task)

After completing any task: build, install, run on the emulator, verify the result
(UI dump / logcat / screenshot), then **show the user the screenshots and ask
whether this is what they expected. Do not start the next task until they approve.**

## Open items

- Generate a Gradle wrapper (builds currently depend on the cached dist above)
- Rename package `com.example.dogfeed` → real app id
- Settings screen has no mockup yet (plan specs it; placeholder screen notes this)
- Plan drift: plan says targetSdk 35; build uses targetSdk 36 / compileSdk 37.1
