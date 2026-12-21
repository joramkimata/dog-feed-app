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

- T1.1 (branch `t1.1-room-schema`, PR #1 merged) Room data layer:
  `data/local/` — entities `Pet`, `FeedingSchedule`, `FeedingLog` (+ `FeedingStatus`
  FED/SKIPPED/LATE/MISSED, `FoodType` DRY/WET/RAW/TREATS enums; "Upcoming" stays
  derived), `DogFeedConverters` (LocalTime as seconds-since-midnight), DAO flows
  (today's timeline join, paged+filtered history via `PagingSource`, day-of-week-aware
  next-feed query), `DogFeedDatabase` v1 with schema JSON exported to `app/schemas/`
  (KSP `room.schemaLocation`), wired through `di/DatabaseModule`. Pet deletion
  cascades schedules+logs; schedule deletion keeps logs with null `scheduleId`.
  19 Robolectric DAO tests green (TZ pinned to UTC on the test task); app re-verified
  launching on DogFeed_Test.

- T1.2 (branch `t1.2-repositories`, PR #2 merged) Repositories + use cases:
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

- T1.3 (branch `t1.3-seed-data`, PR #3 merged) Debug seed data:
  `data/seed/SeedDataSource` — debug builds only (double-gated on
  `BuildConfig.DEBUG`: in `DogFeedApplication.onCreate` and inside
  `seedIfEmpty`), seeds only when the pets table is empty (never duplicates,
  never clobbers user data). Seeds Bella + Max (mockup breeds), 5 daily
  schedules (Bella 07:30/12:30/18:00, Max 08:00/18:10) and a week of logs
  mixing FED/SKIPPED/LATE/MISSED; today's feedings whose time hasn't passed
  are skipped so screens derive them as UPCOMING. `buildFeatures.buildConfig`
  enabled for the DEBUG flag. 3 Robolectric tests (shape, idempotence,
  future-feedings skip); 80 unit tests green. Verified on a cleared fresh
  install: device DB holds 2 pets / 5 schedules / 38 logs.
  Note: pulling the device DB for inspection needs the `-wal` file too
  (`run-as ... cat dogfeed.db-wal`), or recent inserts look missing.

- T2.1 (branch `t2.1-permissions-onboarding`, PR #4 merged) Permissions
  and onboarding gate: `permissions/` — pure `PermissionSnapshot` + gate rule
  (only POST_NOTIFICATIONS and exact alarms are *required*; battery
  optimization is recommended, never blocking) and
  `AndroidReminderPermissionChecker` (live status + Settings-intent builders).
  `ui/onboarding/OnboardingScreen` is a full-screen gate (no bottom nav) with
  honest copy per permission; `DogFeedApp` shows it until the gate is READY.
  `ReminderPermissionsViewModel` re-reads status on every resume (the real
  toggles live in system Settings); Settings placeholder gained a minimal
  three-row status mirror (T3.5 owns the real design). Manifest declares
  POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS;
  USE_EXACT_ALARM deliberately not declared (auto-granted, so the deny path
  could never be exercised; Play restricts it to alarm-clock apps — revisit
  at store time). New dep: hilt-navigation-compose 1.2.0. 7 new pure-JVM gate
  tests (87 total green). Walked on DogFeed_Test from a cleared install:
  deny path (dialog denial keeps the gate, exact-alarms row opens the system
  "Alarms & reminders" page) and grant path (all three granted → gate opens
  to the app; Settings mirrors Allowed).

- T2.2 (branch `t2.2-alarm-scheduler`, PR #5 merged) Exact-alarm scheduler:
  `domain/NextTriggerCalculator` — pure, DST-safe occurrence math extracted
  from `ObserveNextFeed` (wall-clock rebuild + `ZonedDateTime` resolution,
  never fixed 86400s offsets; spring-forward gaps resolve to the first
  instant after the gap, fall-back overlaps fire on the first pass).
  `data/reminder/AndroidReminderScheduler` implements the T1.2 seam: one
  `setExactAndAllowWhileIdle` RTC_WAKEUP alarm per enabled schedule (requestCode
  = scheduleId, `FLAG_IMMUTABLE`), degrades to inexact instead of throwing if
  exact alarms are revoked; `AlarmRescheduleReceiver` re-arms everything on
  BOOT_COMPLETED / MY_PACKAGE_REPLACED (goAsync + Hilt injection);
  `FeedingAlarmReceiver` logs firings until T2.3 adds notification posting.
  DI: binding moved to `di/SchedulerModule`; `NoOpReminderScheduler` deleted.
  App start reconciles (`seedIfEmpty` then `rescheduleAll`, ordered in one
  coroutine) since the OS drops alarms and seeded schedules bypass the
  use cases. Manifest: RECEIVE_BOOT_COMPLETED + both receivers. 11 pure-JVM
  DST/wrap/midnight tests (98 total green). Verified on DogFeed_Test: 5 exact
  alarms armed matching the 5 seeded schedules; after `adb reboot` (app NOT
  launched) the boot receiver re-armed all 5 with fresh handles.

- T2.3 (branch `t2.3-notifications`) Feeding reminder notifications:
  `data/notifications/ReminderTexts` — pure text composition (`mealLabel`
  derived from time of day: <11:00 Breakfast, <17:00 Lunch, else Dinner —
  the model has no meal-name field; `reminderTitle` = "Bella · Dinner · 180 g",
  `reminderBody` = "Scheduled for 18:00"); `NextTriggerCalculator.snoozeTriggerMillis`
  for the +15m math. `data/notifications/FeedingNotifier` owns channel
  `feeding_reminders` (IMPORTANCE_HIGH, ensured at app start) and composes the
  reminder: BigPictureStyle with the pet photo when `Pet.photoUri` resolves
  (always null in seed → falls back to the adaptive launcher icon rendered to
  a Bitmap via Canvas; no photo pipeline yet), AUTO_CANCEL, tap → MainActivity,
  and two actions routed to `data/reminder/FeedingActionReceiver`:
  **Feed now** → `LogFeed(FED)` (whose `onFeedLogged` consumes the occurrence
  and arms the next) + cancel the notification; **Snooze 15m** →
  `ReminderScheduler.snooze(id)` (new seam method) posting a one-shot exact
  alarm on a *separate* PendingIntent (tag `action.SNOOZE_FIRED`) so the
  recurring alarm is never clobbered. `FeedingAlarmReceiver` now posts the
  reminder and, for the plain firing only, arms the next occurrence; the
  snooze re-fire just re-posts. Gotcha found on device: `rescheduleAll`
  (every app start / boot / update) originally cancelled snooze one-shots
  too, silently dropping a pending snooze — it now cancels recurring alarms
  only. 10 new pure-JVM tests (108 total green). Verified on DogFeed_Test
  with schedules inserted 1–2 min ahead via direct DB edit: both notifications
  fired with correct title/body/actions; Feed now logged a FED row
  (plannedAt 17:51:04, actualAt 17:51:36.9) and re-armed; Snooze armed
  +15m exact (exactAllowReason=permission) and **survived a full process
  restart** (SIGKILL + relaunch, snooze handle unchanged) and re-fired on
  time; keyguard visibility verified with a temporary PIN and the
  lock-screen-shows-content setting (a reminder fired while locked showed on
  the keyguard with content). Note: `am force-stop` cancels the app's alarms
  OS-side, so restart tests must SIGKILL via `run-as`, not force-stop.

- T2.4 (branch `t2.4-missed-detection`) Missed-feeding detection & reconcile
  worker: `NextTriggerCalculator.pastOccurrencesBefore` recomputes past-due
  occurrences the DST-safe way (wall clock rebuilt per date, 7-day window,
  newest first); `domain/usecase/ReconcileMissedFeedings` marks every unlogged
  occurrence older than a 30-min grace period MISSED (`actualAt = null`;
  MISSED is stored, UPCOMING stays derived), suppresses occurrences that
  already have any log row, and always finishes with `rescheduleAll()` so the
  same worker heals the force-stop edge (the OS drops this app's alarms/jobs
  on force-stop). The use case is wrapped in a process-level `Mutex` — the
  one-shot and daily passes both fire at app start and would otherwise read
  the log table before either inserts (found on device: double-marked rows).
  `data/work/ReconcileFeedingWorker` (`@HiltWorker`) runs it;
  `data/work/FeedingReconcileWork.enqueue` keeps a unique daily periodic job
  plus a unique one-per-start one-shot (REPLACE). `DogFeedApplication`
  implements `Configuration.Provider` (HiltWorkerFactory) and enqueues the
  work **after** `seedIfEmpty()` + `rescheduleAll()` — enqueueing it earlier
  let the first pass race the async debug seed on fresh installs (schedules
  written, logs not yet → 14 bogus MISSED rows duplicating the seed's).
  `LogFeed` now converts an existing MISSED row in place instead of inserting
  a duplicate. New deps: work-runtime-ktx 2.10.3, hilt-work 1.2.0 (+compiler).
  **Gotcha (cost a debug cycle):** work-runtime 2.10.3's
  `WorkManagerInitializer` initializes WorkManager with default configuration
  *before* `Application.onCreate` and ignores `Configuration.Provider`, so the
  Hilt factory was never consulted (`NoSuchMethodException` on the worker
  ctor, jobs FAILED with 0 attempts). Fix: manifest
  `tools:node="remove"` for `WorkManagerInitializer` inside the androidx.startup
  `InitializationProvider` (keep the provider — emoji2/lifecycle-process/
  profileinstaller initializers live there too). 18 new tests (126 total
  green): pure-JVM reconcile suite incl. NY spring-forward/fall-back and a
  concurrent-pass Mutex regression, 5 `pastOccurrencesBefore` tests, and a
  Robolectric real-Room suite that asserts the actual `observeTimeline` query
  surfaces the MISSED row. Verified on DogFeed_Test by backdating (deleting
  yesterday's 5 seed logs in the pulled DB, app SIGKILLed, no clock change):
  first concurrent pass marked exactly those 5, second marked 0, a third
  restart pass left the full `feeding_logs` dump byte-identical, 5 alarms
  re-armed for tomorrow, WorkSpec rows ENQUEUED (periodic) / SUCCEEDED
  (one-shot). **UI gap:** no screen renders log status yet — Home/History are
  Phase 3 placeholders and `StatusPill` has no MISSED mapping, so MISSED is
  only observable at the data layer until T3.x. Device inspection notes:
  WorkManager's DB is `no_backup/androidx.work.workdb` (+`-wal`/`-shm`), not
  under `databases/`; `WorkSpec.state` 0 ENQUEUED / 1 RUNNING / 2 SUCCEEDED /
  3 FAILED; periodic work resets `run_attempt_count` on each reschedule.

Next up: **Phase 3 / T3.1** — home dashboard per `01_home.png` (first real
screen; will also be where a MISSED/UPCOMING timeline first becomes visible).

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

## Phase 3 UI gotchas (from T3.1 — keep appending)

- `TimelineItem` carries no `actualAt` (it is only built inside
  `ObserveTodayTimeline`). Home synthesizes a logId→actual-time map from
  `logRepository.observeTimeline(today)` for its "Fed at HH:mm" sub-line;
  don't grow the shared domain model per screen.
- `FeedingLog` has no portion column: portions always come from the joined
  schedule, and ad-hoc logs have none (the log sheet shows portion read-only).
  Storing a portion for ad-hoc meals needs a schema migration.
- No `kotlinx-coroutines-test`/Turbine in the version catalog. ViewModel tests
  run on Robolectric — `ui/home/HomeViewModelTest.kt` is the template:
  `viewModelScope` rides the main-looper dispatcher, tests run on that thread,
  and a small `awaitState` helper idles the looper between polls instead of a
  test scheduler.
- Compose BOM 2026.12.00: plain `FilterChip` is stable (no opt-in needed), but
  `ModalBottomSheet` still requires `@OptIn(ExperimentalMaterial3Api::class)`.
- The shared `StatusPill` covers `FeedStatus` only (no MISSED). Home renders
  MISSED through the local pill in `ui/home/TimelineStatusPill.kt`; a later
  phase can fold MISSED into the shared palette and delete that file.

## Workflow rule (user-mandated — follow for every task)

After completing any task: build, install, run on the emulator, verify the result
(UI dump / logcat / screenshot), then **show the user the screenshots and ask
whether this is what they expected. Do not start the next task until they approve.**

## Open items

- Generate a Gradle wrapper (builds currently depend on the cached dist above)
- Rename package `com.example.dogfeed` → real app id
- Settings screen has no mockup yet (plan specs it; placeholder screen notes this)
- Plan drift: plan says targetSdk 35; build uses targetSdk 36 / compileSdk 37.1
