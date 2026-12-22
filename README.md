# Level Up IRL

A cozy, offline-first pixel-art Android app that turns real-life self-improvement into an RPG.
Your avatar's stats (STR, DEX, INT, WIS, CHA, each with detailed sub-stats) come from real assessments.
100 is the average adult and there is no cap. They grow when you train and fade when you don't. Complete habits and quests to earn
coins, then spend them on real-life treats you define or on cosmetics for your character and book-nook room.

- 📜 **Development plan:** [`docs/DEVELOPMENT_PLAN.md`](docs/DEVELOPMENT_PLAN.md)
- 🎨 **Art reference prompts:** [`docs/ART_PROMPTS.md`](docs/ART_PROMPTS.md)
- ⚙️ **CI/CD:** PRs into `main` run tests + lint. Merges to `main` build the app; a **public release** is published
  only when `VERSION_NAME` in [`version.properties`](version.properties) changes.

![v1.2 art](docs/screenshots/v1.2-art.png)

![v1.3 coach, equipment room, training room and lessons](docs/screenshots/v1.3-training.png)

<details><summary>Earlier screenshots</summary>

![Phase 1 screens](docs/screenshots/phase1.png)
![Phase 2 assessment](docs/screenshots/phase2.png)
![Phase 3 goals, quests, trends](docs/screenshots/phase3.png)
![Phase 4 room and cosmetics](docs/screenshots/phase4.png)
![Phase 5 coach and lessons](docs/screenshots/phase5.png)

</details>

## Project layout

| Module | Contents |
|---|---|
| `:app` | Activity, navigation, screens (onboarding, character sheet, habits, activity log, reward shop, settings), daily worker |
| `:core:domain` | Pure-Kotlin game rules: stat scale, sub-stats, decay, XP, training, economy, streaks, hidden willpower, activity catalog |
| `:core:data` | Room database, `GameRepository` (all game actions, transactional), JSON backup |
| `:core:designsystem` | Pixel-art Compose components, palette, Pixelify Sans font, code-defined sprites |

## Building

Requires JDK 17+ and the Android SDK (platform `android-37.2`).

Screenshots of every screen are written to `app/build/screenshots/` by the unit tests.

## Builds

| Flavor | For | Updates |
|---|---|---|
| `github` | Sideloaded APK from GitHub Releases | Settings → Check for updates (GitHub releases) |
| `play` | Google Play (AAB) | Google Play in-app updates |

```bash
./gradlew :app:assembleGithubDebug            # debug APK
./gradlew testDebugUnitTest testGithubDebugUnitTest :core:domain:test lintDebug lintGithubDebug
```

## Releasing

1. Bump `VERSION_NAME` in `version.properties`.
2. Merge to `main`. CI publishes release `vX.Y.Z` with the signed APK.
   Signing secrets must be configured first (see plan §6). CI also builds a signed Play AAB.

Docs: [privacy policy](docs/PRIVACY.md) · [Google Play checklist](docs/PLAY_STORE.md) · [localization](docs/LOCALIZATION.md)

## Licenses

Pixelify Sans font, modified (`tools/art/fix_font.py`): SIL Open Font License 1.1 (`licenses/PixelifySans-OFL.txt`).
