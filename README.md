# Level Up IRL

A cozy, offline-first pixel-art Android app that turns real-life self-improvement into an RPG.
Your avatar's stats (STR, DEX, INT, WIS, CHA, each with detailed sub-stats) come from real assessments.
100 is the average adult and there is no cap. They grow when you train and fade when you don't. Complete habits and quests to earn
coins, then spend them on real-life treats you define or on cosmetics for your character and book-nook room.

A complete workout app is part of it: over 300 exercises for home, gym and outdoors, workouts built for your equipment, level and time, a player with
timers, weight suggestions, programs, statistics, GPS for runs and an optional calorie estimate.

Tell the app what you have at home, from dumbbells to watercolors, a guitar or an old magazine. Workouts, more than 80 ideas for things to do and
the lessons written for you use what's there. A pen and a notebook are always enough.

- 🗺️ **How it works, in diagrams:** [`docs/FLOWS.md`](docs/FLOWS.md)
- 📜 **Game design, architecture and roadmap:** [`docs/DEVELOPMENT_PLAN.md`](docs/DEVELOPMENT_PLAN.md)
- 🏋️ **The workout app inside the app:** [`docs/WORKOUT_PLAN.md`](docs/WORKOUT_PLAN.md)
- 🎨 **Art reference prompts:** [`docs/ART_PROMPTS.md`](docs/ART_PROMPTS.md)
- ⚙️ **CI/CD:** PRs into `main` run tests + lint. Merges to `main` build the app; a **public release** is published
  only when `VERSION_NAME` in [`version.properties`](version.properties) changes.

![v1.2 art](docs/screenshots/v1.2-art.png)

![v2.2 body map with both figures: choosing muscles, an exercise, and statistics](docs/screenshots/v2.2-body-map.png)

![v2.0 training hall, new workout, player, summary and statistics](docs/screenshots/v2.0-workouts.png)

![v2.0 home equipment, its groups, and ideas](docs/screenshots/v2.0-home.png)

<details><summary>Earlier screenshots</summary>

![v1.3 coach, equipment room, training room and lessons](docs/screenshots/v1.3-training.png)
![Phase 1 screens](docs/screenshots/phase1.png)
![Phase 2 assessment](docs/screenshots/phase2.png)
![Phase 3 goals, quests, trends](docs/screenshots/phase3.png)
![Phase 4 room and cosmetics](docs/screenshots/phase4.png)
![Phase 5 coach and lessons](docs/screenshots/phase5.png)

</details>

## Project layout

| Module | Contents |
|---|---|
| `:app` | Navigation and screens (onboarding, character sheet, quests and habits, activity log, training hall, workout player, home equipment and ideas, shop, coach and lessons, tests, settings), home-screen widgets, notifications, background workers |
| `:core:domain` | Pure-Kotlin game rules: stats, tests and norms, decay, XP, economy, streaks, goals and quests, hidden willpower, exercises, workouts, calories, programs, things at home and ideas, coach, cosmetics, badges |
| `:core:data` | Room database, `GameRepository` (all game actions, transactional), `WorkoutRepository`, `HomeRepository`, lesson library, AI providers, settings, JSON backup |
| `:core:designsystem` | Pixel-art Compose components, palette, font, character and room drawing, all art assets |
| `content/lessons` | The lesson library. The app downloads it from `main`, so merged changes reach every installed version |
| `tools` | Scripts for the art ([`tools/art`](tools/art/README.md)) and the lesson manifest (`tools/lessons`) |

## Building

Requires a JDK (CI uses 21) and the Android SDK (platform `android-37.2`).

| Flavor | For | Updates |
|---|---|---|
| `github` | Sideloaded APK from GitHub Releases | Settings → Check for updates (GitHub releases) |
| `play` | Google Play (AAB) | Google Play in-app updates |

```bash
./gradlew :app:assembleGithubDebug            # debug APK
# the same checks as CI:
./gradlew testDebugUnitTest testGithubDebugUnitTest testPlayDebugUnitTest :core:domain:test lintDebug lintGithubDebug lintPlayDebug
```

The tests also write screenshots of the screens to `app/build/screenshots/`.

## Adding or changing a lesson

1. Edit or add a Markdown file in `content/lessons/`. New lessons also need an entry in `manifest.json` with id, sub-stat, level, summary and file.
2. Run `python3 tools/lessons/build_manifest.py`. It fills in title, size, reading time and checksum.
3. Run `./gradlew :core:data:testDebugUnitTest`. `LessonContentTest` checks the structure of every lesson.

## Releasing

1. Bump `VERSION_NAME` in `version.properties`.
2. Merge to `main`. CI publishes release `vX.Y.Z` with the signed APK.
   CI also builds a signed bundle for Google Play. How signing is set up: [plan §6](docs/DEVELOPMENT_PLAN.md#6-cicd).

Docs: [privacy policy](docs/PRIVACY.md) · [Google Play checklist](docs/PLAY_STORE.md) · [localization](docs/LOCALIZATION.md)

## Licenses

Pixelify Sans font, modified (`tools/art/fix_font.py`): SIL Open Font License 1.1 (`licenses/PixelifySans-OFL.txt`).
