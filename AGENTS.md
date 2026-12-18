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

- Data stays on device. Do not add `INTERNET`, `ACCESS_NETWORK_STATE` usage,
  cloud sync, analytics, ads, crash reporting, or remote config.
- Do not re-enable Android auto backup or device-transfer backup.
- Keep permissions minimal: `VIBRATE` and `POST_NOTIFICATIONS` only (plus
  whatever WorkManager merges, which must be reviewed). Never add exact-alarm
  or foreground-service permissions for reminders.
- No medical or efficacy claims in UI strings, notifications, or store copy.
- Timing authority lives in `TrainingEngine` / `TrainingSessionDriver` with a
  monotonic clock. UI animation must not decide phase transitions or outcomes.
- Exactly one session coroutine. Never use `GlobalScope`; cancel on lifecycle
  stop / route exit / ViewModel clear. Session must not survive process death.
- Haptics, sounds and stat writes must be triggered from one-shot effects or
  explicit actions, never from composition or recomposition.
- Stats writes are idempotent by `sessionId`; cancelled or incomplete sessions
  are never recorded.
- Session failures are gentle: a late/tap/early release records a missed rep
  and the session continues. Do not add failure dialogs or guilt copy.

## Review focus

Treat these as blocking:

- crash / ANR / leaked coroutine or timer / stuck pointer-down state;
- wrong phase boundary, wrong compliant/missed judgement, duplicate or missing
  completion, duplicate stats;
- data loss, schema downgrade overwrite, backup/network/privacy regression;
- missing tests on the above;
- red CI or lint errors.

Style, naming and optional refactors are suggestions. Vibration strength, sound
character, animation smoothness, notification delivery on OEM power managers,
copy tone, and notification-permission UX cannot be verified statically — mark
them `device-QA` and leave them to the manual checklist.

Do not edit code, commit, push, or merge. Post review comments only.
