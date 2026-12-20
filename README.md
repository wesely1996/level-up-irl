# Level Up IRL

A cozy, offline-first pixel-art Android app that turns real-life self-improvement into an RPG.
Your avatar's stats (STR, DEX, INT, WIS, CHA, EQ, each with detailed sub-stats) come from real assessments.
100 is the average adult and there is no cap. They grow when you train and fade when you don't. Complete habits and quests to earn
coins, then spend them on real-life treats you define or on cosmetics for your character and book-nook room.

- 📜 **Development plan:** [`docs/DEVELOPMENT_PLAN.md`](docs/DEVELOPMENT_PLAN.md)
- ⚙️ **CI/CD:** PRs into `main` run tests + lint. Merges to `main` build the app; a **public release** is published
  only when `VERSION_NAME` in [`version.properties`](version.properties) changes.

## Project layout

| Module | Contents |
|---|---|
| `:app` | Activity, navigation, screens (character sheet, settings + update check) |
| `:core:domain` | Pure-Kotlin game rules: stat scale, sub-stats, decay, XP, hidden willpower, versions |
| `:core:designsystem` | Pixel-art Compose components, palette, Pixelify Sans font, code-defined sprites |

## Building

Requires JDK 17+ and the Android SDK (platform `android-37.2`).

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew testDebugUnitTest :core:domain:test lintDebug
```

## Releasing

1. Bump `VERSION_NAME` in `version.properties`.
2. Merge to `main`. CI publishes release `vX.Y.Z` with the signed APK.
   Signing secrets must be configured first (see plan §6).

## Licenses

Pixelify Sans font: SIL Open Font License 1.1 (`licenses/PixelifySans-OFL.txt`).
