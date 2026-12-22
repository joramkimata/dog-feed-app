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

- Phase 3 (T3.1–T3.5, branch `phase3-screens`, PR #8 merged) — all five real
  screens implemented, integrated and device-verified: Home dashboard
  (hero + today timeline + streak), schedule editor (create/edit + M3
  time picker), paged History (All/This week/per-pet filters, weekly card),
  Pets (cards, add/edit sheet, photo pipeline into `files/pet_photos/`,
  remove-confirm), Settings (permission mirror, quiet hours, test
  notification, about). Room v2 adds `feeding_schedules.notes`
  (`MIGRATION_1_2`, verified in place over a v1 install). Placeholders
  deleted except the log sheet + pet shims in
  `ui/editor/EditorPlaceholderScreens.kt` (shims dropped in TASK-16).

- TASK-14 (branch `t14-missed-backfill-fix`, PR #9 merged) — Room v3 adds
  `feeding_schedules.createdAt` (`MIGRATION_2_3`, `DEFAULT 0` legacy
  sentinel) and the reconcile guard that skips occurrences predating the
  schedule; `UpsertSchedule` owns the column. Kills the bogus-MISSED
  backfill defect (see "Fixed defect" below for the semantics). 234 unit
  tests green; v2→v3 migration + repro verified on device.

- Phase 4 started (TASK-16, branch `t16-housekeeping`, PR #10 merged) — app id
  renamed `com.example.dogfeed` → `tz.co.izwebgroup.dogfeed` (user's choice;
  installs as a **new app**, old data does not carry over), Gradle wrapper
  9.7.1 committed, unreachable `PET_NEW`/`PET_EDIT`/`LOG_SHEET` routes +
  `EditorPlaceholderScreens.kt` dropped, release signing config +
  `versionName "1.0.0"` / `versionCode 2`. See "App id and release signing"
  under Build and run. Note: the old `com.example.dogfeed` install is still
  on DogFeed_Test and wakes on BOOT_COMPLETED — harmless, but it adds noise
  to logcat after reboots.

- TASK-18 (branch `t18-dark-theme`) — T4.1 dark-theme pass, brand-only (no
  dynamic color, no new settings, per user decision). Audit result: every
  screen except the Home hero card was already fully token-driven, and the
  derived dark scheme clears WCAG AA 4.5:1 everywhere (status pills 5.4–6.9:1,
  bottom nav 5.4:1, weekly card 5.4:1, settings text ~10:1). The one defect
  cluster was the hero card, fixed in the theme layer via a new
  `ui/theme/HeroColors.kt` (`DogFeedHeroColors` + `LocalDogFeedHeroColors`,
  provided by `DogFeedTheme` next to the status palette):
  - **Dark hero was unreadable:** the card filled with `primary` (#FFB950
    bright gold) while its label/detail used `onPrimaryContainer` (#FFDFA6
    cream) — 1.3:1. The card now fills with `primaryContainer` (#5E4200) and
    all text is `onPrimaryContainer` (#FFDFA6, 7.2:1); M3 convention — large
    colored surfaces use container tones in dark — and it matches the rest of
    the dark UI (weekly card, FAB, nav indicator are all dark containers).
  - **Ring:** the progress arc (`primaryContainer` #5E4200) was ~1.4:1
    against the hardcoded track (#A98A4A) on the gold card. The track keeps
    the mockup's #A98A4A in **both** schemes (the mockup's own track is ~2:1
    on the light card); the dark arc is now `onPrimaryContainer` cream (7.2:1
    on the card, 2.6:1 vs track — the light scheme's exact ratios).
  - **Light hero deviation fixed:** the label/detail rendered
    `onPrimaryContainer` (#261A00 on #7C5800, 2.6:1, fails AA); the mockup
    (gen_mockups.py) actually uses `PRIMARY_CONT` #FFDFA6 (5.0:1). Light now
    matches the mockup exactly — the only intentional light-mode change.
  - Light status-pill pairs (3.3–3.8:1) are mockup-exact and deliberately
    untouched. Notifications use system styling (no app colors), so dark is
    handled by the OS. 234 unit tests green; all five screens + dialogs +
    both bottom sheets verified on DogFeed_Test in dark, three light spot
    checks (screenshots in the workstream space under `verification/`).

- TASK-17 (branch `t17-accessibility`) — accessibility & ergonomics pass
  (rebased on the TASK-18 dark-theme merge): content descriptions on the
  hero countdown ring, pet-photo avatars and day chips (full day names,
  with selection state, instead of bare "M"/"T" letters); 48dp touch
  targets on `DayChip`, `StepperButton`, `FilterChip` and the quiet-hours
  `TimeRow` (transparent target boxes around the mockup-compact visuals,
  so the design is unchanged); font-scale hardening — fixed row heights
  on Home timeline rows and pet cards became `heightIn(min = …)`, hero
  title/detail allow two lines, the editor's feed-time row uses `FlowRow`
  so the display-size time wraps instead of overflowing at 200%, and the
  pet edit sheet scrolls. `minimumInteractiveComponentSize` comes from
  `androidx.compose.material3` (not `foundation.layout`); it is stable in
  M3 1.5. `FlowRow` needs `@OptIn(ExperimentalLayoutApi::class)`. This
  emulator's `cmd uimode` has no `font` subcommand — set the scale with
  `settings put system font_scale 2.0` and restore with `1.0`.

- TASK-19 (branch `t19-test-hardening`) — T4.3 test hardening: the first
  **on-device instrumentation suite** (24 tests, green on DogFeed_Test / API 37),
  complementing the 234 JVM/Robolectric unit tests. New `app/src/androidTest/`
  source set + custom `DogFeedTestRunner` (Hilt 2.61 has **no** `HiltTestRunner`;
  the runner swaps in `HiltTestApplication` — skipping seed/worker/alarm
  start-up — and re-grants POST_NOTIFICATIONS + SCHEDULE_EXACT_ALARM every run,
  since reinstall drops them). Coverage:
  - **Data layer on real device SQLite** (not Robolectric):
    `DogFeedDaoInstrumentedTest` (12) — schedule CRUD, observer
    ordering/filtering/cascade invalidation, pet-delete cascade, schedule-delete
    keeps logs (FK SET NULL), timeline join + day boundaries, `observeNextFeed`
    weekday-bit math, `markLogged`, occurrence/count/since lookups.
    `LogFeedInstrumentedTest` (5) — the **MISSED-row conversion** branch (a late
    log converts the existing MISSED row in place; MISSED→SKIPPED; quick-log
    updates by id; ad-hoc log without a schedule) that the unit `LogFeedTest`
    never reached. `DogFeedMigrationInstrumentedTest` (2) — the full v1→v2→v3
    chain over a **genuine v1 artifact** (DDL verbatim from
    `app/schemas/.../1.json`, identityHash `d9ff5399…`, seeded 2/2/2 rows): legacy
    data intact post-upgrade, table shape equals a fresh in-memory v3, all five
    indices survive, writes work after, and a second open doesn't re-run.
  - **Compose UI on the real app graph** (`createAndroidComposeRule<MainActivity>`
    under `HiltTestApplication`, so the `@AndroidEntryPoint` activity shares the
    test's injected `DogFeedDatabase`): `HomeTimelineInstrumentedTest` — hero
    resolves the next feeding and the "Today" timeline renders the seeded FED log;
    `ScheduleEditorInstrumentedTest` — fill the editor (pet dropdown, food chip,
    portion stepper, notes) → save → assert the row persisted via the repository;
    `HistoryFilterInstrumentedTest` — a per-pet chip narrows the paged visible set.
    Tests key off existing text/contentDescriptions only — **no `testTag` added to
    app code**. `BaseDogFeedUiTest` resets the file-backed DB between tests and
    polls the semantics tree (the screens are Room-flow-driven, so seeds land
    asynchronously).
  App-code changes: **none** — tests + build config only. New androidTest deps
  (androidx.test junit/core/runner, espresso, hilt-android-testing, Compose
  `ui-test-junit4` + debug-only `ui-test-manifest`). See "Running the
  instrumentation suite" under Build and run for how to run it and why the green
  must be verified from the result XML.

Next up: **Phase 4 / T4.x** per `IMPLEMENTATION_PLAN.md` (polish pass).

## Build and run

Build with the committed Gradle wrapper (9.7.1, TASK-16):

```sh
cd /Users/claude-code/Documents/dogfeed && ./gradlew :app:assembleDebug
```

Emulator: use the **DogFeed_Test** AVD only (`~/Library/Android/sdk/emulator/emulator -avd DogFeed_Test`).
The machine's other AVDs (Pixel_10_Pro, Dj_Young_Me, MOBO_YF051D) hold the user's
own apps and data — never wipe, reset, or reinstall over them.

```sh
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB install -r app/build/outputs/apk/debug/app-debug.apk
$ADB logcat -c && $ADB shell am start -n tz.co.izwebgroup.dogfeed/.MainActivity
$ADB shell dumpsys activity activities | grep topResumedActivity   # confirm launched
$ADB logcat -d -s AndroidRuntime:F                                  # confirm no crash
$ADB shell uiautomator dump /sdcard/ui.xml && $ADB shell cat /sdcard/ui.xml  # verify UI text
$ADB exec-out screencap -p > screenshot.png                         # for the user to review
```

Note: uiautomator dumps omit FloatingActionButton nodes; verify FABs by tapping
their coordinates or pixel-scanning a screenshot, not by dump text alone.

### Running the instrumentation suite (TASK-19)

The on-device suite lives in `app/src/androidTest/` and runs on **DogFeed_Test**
only (same AVD rules as above). Full run through Gradle:

```sh
./gradlew :app:connectedDebugAndroidTest --max-workers=4
```

For iteration, a direct `am instrument` is faster and sidesteps the flaky Gradle
device provider (caveat below). Build + install both APKs, then run one class or
the whole suite:

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --max-workers=4 -q
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB install -r -t app/build/outputs/apk/debug/app-debug.apk
$ADB install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# one class:
$ADB shell am instrument -w \
  -e class tz.co.izwebgroup.dogfeed.ui.HomeTimelineInstrumentedTest \
  tz.co.izwebgroup.dogfeed.test/tz.co.izwebgroup.dogfeed.DogFeedTestRunner
# whole suite (drop the -e class flag):
$ADB shell am instrument -w \
  tz.co.izwebgroup.dogfeed.test/tz.co.izwebgroup.dogfeed.DogFeedTestRunner
```

**Verify the green — don't just trust it.** `connectedDebugAndroidTest` has, on
this emulator, printed BUILD SUCCESSFUL while the XML recorded a crash, and once
reported "No compatible devices connected" after `system_server` died. Read the
authoritative counts from
`app/build/outputs/androidTest-results/connected/debug/TEST-*.xml`; the root tag
is `<testsuites>` (a parser that only looks for `<testsuite>` at the root reads
zero). A Kotlin-only compile check is `./gradlew :app:compileDebugAndroidTestKotlin`.

### App id and release signing (decided in TASK-16)

- **Application id / namespace: `tz.co.izwebgroup.dogfeed`** (user's chosen
  id). The old `com.example.dogfeed` install on test devices stays
  untouched — different applicationId = different app on the device.
- **Sideload-only release signing.** The keystore lives **outside the repo**
  at `~/.dogfeed/keystore.jks` (alias `dogfeed`, store+key password
  `dogfeed-sideload`, RSA 2048, valid 10 years, CN=DogFeed Sideload).
  **This is a dev/sideload keystore, not a store-grade key** — the
  credentials above are deliberately recorded here because the artifact is
  throwaway; if DogFeed ever ships to Play, generate a fresh upload key.
- The repo holds only a gitignored `keystore.properties` (repo root) that
  points at it; `app/build.gradle.kts` reads it when present and otherwise
  builds `app-release-unsigned.apk`, so clean checkouts never break.
  Never commit the keystore or the properties file (`*.jks`/`*.keystore`
  are gitignored as a safety net).
- **Back up `~/.dogfeed/keystore.jks`** — losing it means losing the ability
  to ship updates signed the same way (sideloaded installs won't upgrade in
  place across a signing-key change).

## Toolchain quirks (do not "fix" these)

- AGP 9.5.3 compiles Kotlin built-in. **Never apply `org.jetbrains.kotlin.android`**
  — the build fails with "no longer required since AGP 9.0".
- `compileSdk = 37` + `compileSdkMinor = 1`: Compose BOM 2026.12.00 needs API 37.1.
- KSP `2.3.16` (KSP now versions independently of Kotlin), Hilt `2.61`,
  Navigation-Compose `2.10.2`.
- `gradle.properties` pins `org.gradle.java.home` to the Android Studio JBR —
  machine-specific; revisit before CI or cloud machines.
- Application id is `tz.co.izwebgroup.dogfeed` since TASK-16 (was
  `com.example.dogfeed`); device commands like `run-as`, `pm clear` and the
  launcher component all use the new one.
- **Hilt 2.61 ships no `HiltTestRunner`.** Instrumentation uses the custom
  `tz.co.izwebgroup.dogfeed.DogFeedTestRunner` (an `AndroidJUnitRunner` that swaps
  in `HiltTestApplication` and re-grants runtime permissions each run), wired via
  `testInstrumentationRunner` in `app/build.gradle.kts`. `androidx.test:runner` is
  declared explicitly because Hilt no longer pulls it transitively.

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
- The shared `StatusPill` now covers every `FeedStatus` **including MISSED**
  (folded in during Phase 3 integration: `FeedStatus.MISSED` + a `missed` pair
  in `DogFeedStatusPalette`, sharing the Skipped/Late glyph and amber-warn
  colors). `ui/home/TimelineStatusPill.kt` and `ui/history/HistoryStatusPill.kt`
  are pure `TimelineStatus`/`HistoryRowStatus` → `FeedStatus` mappers now —
  don't add styling to them.

## Device-verification learnings (Phase 3 integration — keep appending)

Automation facts for DogFeed_Test (API 37), all learned the hard way:

- **`adb root` is refused** ("production builds") — the device clock cannot
  be moved. Arrange time-dependent states by editing
  `feeding_schedules.timeOfDay` (seconds since midnight) in the DB instead.
- **`pidof` returns empty inside `run-as`.** Get the pid with
  `run-as tz.co.izwebgroup.dogfeed ps -e -o PID,NAME | grep dogfeed`, then kill it
  with `run-as … kill <pid>` (SIGKILL — `am force-stop` would cancel alarms).
- **DB edit workflow:** kill the app → pull `dogfeed.db` + `-wal` + `-shm` via
  `run-as … cat databases/<f>` → edit on host with `sqlite3` → push back with
  `run-as … sh -c 'cat > databases/<f>'`. **After editing, also delete the
  device's `-wal`/`-shm`** (or pull them together with the edited main file):
  a stale WAL left on the device replays over the pushed main file on next
  launch and resurrects deleted rows (cost a debug cycle: "deleted" MISSED
  logs reappeared because the host-side `sqlite3` checkpoint had merged and
  removed the local WAL, so only the main file was pushed).
- **The soft keyboard renders blank and steals key events.** Gboard's window
  exists (`mInputShown=true`) but paints nothing, and while it is shown
  `input text`/keyevents go to it and vanish. To type into a Compose field:
  tap the field → `KEYCODE_BACK` (hides the IME, focus stays) → `input text`.
  The **last character of each `input text` call often drops** — type a
  sacrificial trailing char (`'Rexz'`) and verify via `uiautomator dump`;
  re-check `mInputShown` before every key burst (the IME re-shows itself).
- **M3 `TimePickerDialog` exposes its clock positions as content-desc**
  (`"9 o'clock"`, `"0 minutes"`, `"Select AM or PM"`) — dump, find the node,
  tap it. No typing needed. The schedule editor's picker and Settings'
  quiet-hours picker are both this dialog.
- **FABs are invisible to `uiautomator dump`.** Locate them by pixel-scanning
  a screenshot: `sips -s format bmp shot.png --out x.bmp`, parse the 32bpp
  BMP in pure Python (no PIL/ImageMagick on this host; note `sips` writes
  top-down, 4-byte pixels). Home's extended FAB (primaryContainer `#FFDFA6`)
  sits at center (886, 2011); tapping y≈2130 hits the bottom nav instead.
- Bottom-nav tab centers: Home (127,2274), Pets (403,2274), History (677,2274),
  Settings (953,2274). Home top bar: "+" (880,220), avatar (985,220).
- Screenshots taken immediately after `am start` can capture a blank white
  launch frame — re-navigate (tap a tab) and wait ~3 s before `screencap`.
- Layouts shift when a snackbar appears or the IME shows/hides: always re-dump
  for coordinates before tapping; never reuse stale bounds.
- `ObserveTodayTimeline` derives UPCOMING rows only for schedules with **no
  log today**; a schedule that already has any log today renders only its
  logged rows (a backdated MISSED log can hide later occurrences the same
  day — designed behavior, but surprising when inspecting the timeline).

(TASK-18 additions — keep appending:)

- **`sips` BMPs are B,G,R on disk, not R,G,B.** The pixel-scan recipe above
  reads every color with red and blue swapped unless you reverse the first
  and third byte (cost a debug cycle: correct dark screenshots "read" as
  teal because #5E4200 came out #00425E). Sanity-check against a known
  token before trusting a scan.
- **Host load ANRs the emulator.** With a parallel agent building, host load
  hit ~139 and both system_server and DogFeed ANRing ("executing service …
  SystemJobService, waited 70429ms"); the app itself was fine (the worker
  reported SUCCESS). Recover by checking `uptime` on the host, waiting for
  load to drop, then `am force-stop` + relaunch. Before publishing any
  screenshot, histogram it (`sips` → BMP → Counter) — an ANR dialog or a
  blank frame is not evidence.
- **After `adb reboot` the screen is locked and black.** `screencap` then
  returns a near-black frame. Wake and unlock first:
  `input keyevent KEYCODE_WAKEUP` + `wm dismiss-keyguard`, then `am start`.
- `cmd uimode night {yes|no|auto}` forces the theme system-wide; Compose
  picks it up via `isSystemInDarkTheme()` with a configuration change (a
  few seconds, no relaunch needed). Restore to `auto` when done so the test
  device isn't left forced.

## Fixed defect (found during Phase 3 integration — fixed in TASK-14)

`ReconcileMissedFeedings` looks back `WINDOW_DAYS = 7` and marks **every**
unlogged past occurrence of an enabled schedule MISSED. Before TASK-14
`FeedingSchedule` had no `createdAt`, so a **newly created** schedule got a
week of bogus MISSED logs on the next reconcile pass (app start / worker
tick). Repro on device: created "Max · Dinner 22:20 M–F" at 03:24 → restart
→ 5 MISSED rows for Dec 15–18 + 21 (days before the schedule existed).

**The fix (Room v3, `MIGRATION_2_3`):** `FeedingSchedule.createdAt` (epoch
millis) with three rules worth remembering:

- **Ownership:** `UpsertSchedule` stamps `createdAt = nowMillis` on insert
  and always carries the stored row's value on update (callers rebuild the
  entity from form state, so the use case — not the caller — owns the
  column). Seed data inserts through the repository directly and stays at 0.
- **The guard:** the reconcile pass skips any occurrence with
  `occurrenceMillis < schedule.createdAt`. An occurrence exactly at
  `createdAt` still counts (the schedule existed when it fired). Quiet
  hours, the 30-min grace and idempotency are untouched.
- **0 is the legacy sentinel:** `MIGRATION_2_3` backfills existing rows with
  `DEFAULT 0` = "predates this column"; the guard exempts 0, so every
  schedule that existed before the fix keeps the full 7-day lookback
  byte-for-byte (deliberate: deterministic migration, nothing tied to the
  window size). Corollary: a schedule created on **v2** between the defect
  being found and the v3 migration keeps 0 and can still backfill once —
  accepted, since those rows already existed pre-migration.

## Workflow rule (user-mandated — follow for every task)

After completing any task: build, install, run on the emulator, verify the result
(UI dump / logcat / screenshot), then **show the user the screenshots and ask
whether this is what they expected. Do not start the next task until they approve.**

## Open items

- ~~Generate a Gradle wrapper~~ done in TASK-16 (`./gradlew`, Gradle 9.7.1)
- ~~Rename package~~ done in TASK-16 → `tz.co.izwebgroup.dogfeed`
- ~~Unreachable placeholder routes~~ dropped in TASK-16 (`PET_NEW`/`PET_EDIT`/
  `LOG_SHEET` + `EditorPlaceholderScreens.kt`; pet add/edit lives in the
  Pets-tab sheet, the FAB opens the real log sheet overlay)
- Plan drift: plan says targetSdk 35; build uses targetSdk 36 / compileSdk 37.1
