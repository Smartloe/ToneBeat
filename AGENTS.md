# AGENTS.md — ToneBeat（节拍提拉）

This file is the project brief for Codex and any automated reviewer.

## Product

Native Android MVP for a two-minute paced "tighten / hold / relax" exercise.
Local-only: no account, no network, no analytics, no medical diagnosis or
efficacy claims. Chinese UI copy is product surface: keep it calm and literal;
never use medical claims such as treatment, cure, recovery, or guaranteed
results.

## Required verification

Every change must run and pass:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

A pull request is not ready while this command fails or lint reports an error.

## Module boundaries

- `:core:rhythm` — pure Kotlin/JVM. State machine, presets, session driver,
  clock and sensory ports. Must not import Android classes.
- `:core:data` — Android library. Typed DataStore files, settings/stats
  repositories, WorkManager reminder scheduling, notification helpers.
- `:feature:training` — Compose screens, `ToneBeatViewModel`, gesture adapter,
  Android sensory implementation.
- `:app` — manifest, Application, manual dependency wiring, navigation, theme.

Dependency direction: `:app -> :feature:training -> :core:data`, and
`:feature:training -> :core:rhythm`. Do not reverse these dependencies.

## Hard constraints

- Practice data, settings and stats stay on device. Never upload them. Network
  access is allowed only for app updates: `api.github.com` to list releases and
  `github.com` / `objects.githubusercontent.com` to download the APK asset.
  Do not add cloud sync, accounts, analytics, ads, crash reporting, remote
  config, or arbitrary download hosts. Update URLs must be HTTPS.
- Do not re-enable Android auto backup or device-transfer backup.
- Permissions are limited to `VIBRATE`, `POST_NOTIFICATIONS`,
  `INTERNET` (updates only), `REQUEST_INSTALL_PACKAGES` (hand APK to the system
  installer), and WorkManager's merged `WAKE_LOCK` /
  `RECEIVE_BOOT_COMPLETED` / `ACCESS_NETWORK_STATE`. Remove any unwanted merged
  permission explicitly. Never add exact-alarm or foreground-service
  permissions for reminders.
- Never attempt silent installation or bypass the system installer. Verify
  downloaded APK size and SHA-256 when the release provides a digest, and only
  expose the app's private update cache through FileProvider.
- No medical or efficacy claims in UI strings, notifications, or store copy.
- Timing authority lives in `TrainingEngine` / `TrainingSessionDriver` with a
  monotonic clock. UI animation must not decide phase transitions or outcomes.
- Exactly one session coroutine. Never use `GlobalScope`; cancel on lifecycle
  stop / route exit / ViewModel clear. Session must not survive process death.
- Haptics, sounds and stat writes must be triggered from one-shot effects or
  explicit actions, never from composition or recomposition.
- Stats writes are idempotent by `sessionId`; cancelled or incomplete sessions
  are never recorded.
- Training is hands-free: phases advance automatically. Do not add press/hold
  compliance, pass/fail scores, or failure dialogs. Cancel and incomplete
  sessions are the only non-recorded outcomes.

- The rhythm-tile mode is optional local game feedback only: its score and
  Perfect/Good/Miss labels must never be described as judging muscle
  correctness or health outcomes, and must not change the rule that one
  completed session records one group. Keep the four-lane beat chart
  deterministic per session/seed and cover timing windows, misses and combo
  resets with unit tests.
- Both modes share one session engine/timer; rhythm input must not create a
  second session timer or leak the 40 ms ticker after cancel/complete.

## Review focus

Treat these as blocking:

- crash / ANR / leaked coroutine or timer;
- wrong phase boundary/duration, skipped or duplicated reps, duplicate or
  missing completion, duplicate or missing stats;
- reintroducing touch-based outcome judging (pressing/holding the screen says
  nothing about the exercise; the session advances automatically);
- data loss, schema downgrade overwrite, backup/network/privacy regression
  (including uploads of practice data or non-update network calls);
- updater accepting non-HTTPS or arbitrary URLs, skipping size/digest checks,
  exposing files outside the update cache, or trying to install without the
  system confirmation flow;
- missing tests on the above;
- red CI or lint errors.

Style, naming and optional refactors are suggestions. Vibration strength, sound
character, animation smoothness, notification delivery on OEM power managers,
copy tone, and notification-permission UX cannot be verified statically — mark
them `device-QA` and leave them to the manual checklist.

Do not edit code, commit, push, or merge. Post review comments only.
