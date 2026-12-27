# Level Up IRL: development plan

> An offline-first, lightweight Android app that turns real-life self-improvement
> (exercise, learning, creativity) into a cozy pixel-art RPG.
> Your avatar's stats mirror *you*: they grow when you train and fade when you don't.

**Status:** version 2.0.0; all planned phases are done. §1–4 describe the app as it is today, §5 is its history, and
§5b lists what's left. Diagrams of every rule and flow: [`FLOWS.md`](FLOWS.md).

---

## 1. Product vision

| Pillar | What it means |
|---|---|
| **Honest stats** | Stats come from real assessments, not just checkbox spam. 100 = the average adult in every stat. No upper cap. |
| **Use it or lose it** | Stats slowly degrade if their category is neglected, the same way real fitness and skills do. |
| **Cozy, not grindy** | "Book nook" aesthetic: warm wood, candle light, bookshelves, plants, parchment UI, combined with D&D-style character sheets and leveling. |
| **Offline & light** | Everything except new lessons, AI lessons and update checks works without internet. The release APK is about 4 MB; the budget is 25 MB. No accounts, no ads, no tracking. |
| **Rewards that matter** | Coins earned in the app buy real-life treats the user defines ("30 min gaming" = 150 coins) and cosmetic items for the avatar and the room. |

**Visual reference:** the original 4-screen mockup (Character Sheet, Daily Quests & Habits,
Testing screen, Book Nook AI Coach). **Feature references:** Habitica (habits/dailies/to-dos,
gold → rewards, custom rewards) and Gamify (life-RPG stats and leveling). We take
inspiration from their mechanics only. All art, names and content are original.

---

## 2. Game design

How the game works in version 2.0.0. The same rules as diagrams, with links to the code: [`FLOWS.md`](FLOWS.md).

### 2.1 Stats

Five visible core stats plus one **hidden** stat. Each core stat breaks down into **sub-stats** ("skills"): tapping a stat
on the character sheet shows them. A core stat is the mean of its sub-stats and is never stored, only computed
(`core/domain/.../stats/Stat.kt`). EQ was part of the mockup and is a possible later feature, see §10.

| Stat | Raised by, for example | Sub-stats and the test that measures each |
|---|---|---|
| **STR** Strength | Strength workouts, push-ups, squats, plank | Upper body (push-ups) · Lower body (squats in 60 s) · Core (plank hold) · Muscular endurance (wall sit) |
| **DEX** Dexterity | Running, cycling, sports, yoga | Agility (line hops in 30 s) · Cardio endurance (jumping jacks in 60 s) · Reaction time (tap test) · Balance & flexibility (one leg, eyes closed) |
| **INT** Intelligence | Reading, studying, language learning | Science · History · Geography · Language & literature · Mathematics (one quiz each) |
| **WIS** Wisdom | Puzzles, chess, coding, memory training | Logic (ordering puzzles) · Pattern recognition (number patterns) · Working memory (digit span) · Problem solving (word problems) |
| **CHA** Charisma & Creativity | Drawing, music, writing, time with people | Creativity (uses for an everyday object) · Expression · Social confidence (one self-report each) |
| **WIL** Willpower *(hidden)* | Beating daily quests, finishing tests | Derived from behavior, see 2.3a |

### 2.2 The 100-point scale

Every stat is a **normalized score on an IQ-style scale**:

```
score = 100 + 15 × (result − population_mean) / population_sd
```

- Means and standard deviations are in `core/domain/.../assessment/Norms.kt`. Physical norms depend on **age band and sex** (asked
  during onboarding); mental tests use one adult norm. For reaction time, lower is better.
- 100 = average adult, 115 = top ~16 %, 130 = top ~2 %. **No upper cap**: training keeps adding points. The floor is 1.
- Every sub-stat stores two numbers: its current **value** and its **baseline**, the last test score (100 before the first test).
  Training raises the value, neglect lowers it, and a test sets both to the new score.
- The scores are game approximations, not clinical IQ or medical fitness measures. The first screen and the test list say so.

### 2.3 Assessment ("Quick Start Check")

- **20 independent tests**, exactly one per sub-stat, grouped by stat. Results are saved after every test, so the player can
  **take a break between any two tests** and continue later.
- **Quitting mid-test** (after a confirmation) is recorded as a `PatienceEvent` and lowers hidden willpower. The rule is
  explained before every test.
- Physical tests: guided timer or stopwatch with beeps, then the player enters the count. Impossible numbers aren't saved.
- Quizzes draw 10 of 20 questions per subject from `QuestionBank.kt`. Number patterns, ordering puzzles and word problems
  are **procedurally generated** (`Generators.kt`), so they don't run out and use no copyrighted test material.
- **Retest:** any single test can be repeated after 7 days (physical) or 3 days (all others). The new score replaces the old one,
  whether it's higher or lower.

### 2.3a Willpower (hidden)

Willpower is **never shown** to the player. It starts at 100 and sets how close to their limit suggested tasks are:

| Willpower | Task intensity | Example (max 20 push-ups) |
|---|---|---|
| Low (≤ 70) | 80 % of the measured max, 4 sets | 4 × 16 |
| Average (100) | ~87 %, 3 sets | 3 × 17 |
| High (≥ 145) | up to 97 %, 3 sets | 3 × 19 |

- It scales the targets of suggested goals, the reps and seconds in workouts, and whether AI lessons ask for easy or challenging practice.
- **Raising it:** +1.5 for beating a full-size daily quest by at least 20 %, at most once a day (an undo takes it back); +0.5 for
  finishing a test.
- **Lowering it:** −2 for quitting in the middle of a test. Breaks *between* tests are free.
- Suggested push-up goals also grow by 2 % per week since the last push-up test, up to 12 %, but never past the measured maximum per set.
- Implemented in `core/domain/.../willpower/Willpower.kt`.

### 2.4 Progression & XP

- The **character level** comes from total XP. Going from level *n* to *n* + 1 takes `50 × n^1.6` XP.
- Activities give XP, coins and points for one or more sub-stats. Example: 30 min of reading = 30 XP, 15 coins and
  +0.9 Language & literature. 100 push-ups = 40 XP, 20 coins and +2 Upper body, the most one day allows.
- **Diminishing returns** per sub-stat and day: the first point counts in full, the next two count half, more doesn't count.
  A sub-stat grows by at most 2 points a day, so logging 10 hours in one day can't be exploited.
- Reaching a level pays 25 × level coins, once per level.

### 2.5 Degradation ("use it or lose it")

- Each stat has a **category**: Physical (STR, DEX), Mental (INT, WIS), Creative & social (CHA).
- Grace period: **2 days** without an activity, workout or habit in the category. A test doesn't count as training.
- From the third day: **−1 per day** for every sub-stat of the category, applied by the daily tick. The tick runs when the app is
  opened and every 6 hours in the background (`DailyTickWorker`), and catches up after the phone was off.
- **Decay floor**: a sub-stat never decays below 90 % of its baseline (realistic detraining).
- **Early warning** on the character sheet, the Stat Watch widget and as an optional notification, one day before the first loss.
- **No vacation mode.** Decay always applies. The player can **pause notifications** (today or 1 week) or **turn them off**,
  all at once or per kind (habit reminders, decay warnings, goal prompts).

### 2.6 Goals & quests

- One **weekly goal** (weeks start on Monday) and one **monthly goal**. The app opens with a cozy "Plan your week" or "Plan your
  month" scroll until both are set.
- Four suggestions: one for each of the three stats that need it most (fading first, then the weakest) and one for
  regular training days. The player can also write their own: an amount of one activity, or active days in a category.
- Every running goal gives one **daily quest**: what's left, divided by the days left.
- Quests and goals pay **coins** as soon as they are reached: 15 per quest, 120 per week, 500 per month. Goals smaller than about two
  average sessions a week pay proportionally less. An undo takes the coins back.

### 2.7 Habits & activity log

- A **habit** has a name, one sub-stat it trains and a difficulty. It is checked off once a day: 10 XP, +0.3 raw points and
  5, 10 or 20 coins.
- Streaks raise a habit's coins evenly from × 1.0 to × 1.5 at 30 days. Missing a whole day ends the streak.
- The **activity log** has 32 built-in activities, each training one or more sub-stats (`ActivityCatalog.kt`).
- Everything logged today can be undone, including its effects on quests, goals, streaks and hidden willpower.
- **Training hall:** a complete workout app with 309 exercises, a player with timers, programs, history, statistics, GPS and calorie estimates. A
  finished workout is logged as one activity that credits the skills it trained. Details: [`WORKOUT_PLAN.md`](WORKOUT_PLAN.md).
- **Home equipment:** the player ticks what they have at home, in eight sections (workouts, arts & crafts, music, games & puzzles, kitchen, garden &
  nature, tools & tech, books & learning) that are split into groups, and can add their own things. A pen, a notebook and the phone are taken for
  granted. The app then offers ideas that need nothing else (`IdeaCatalog.kt`), each with steps, a time and, where needed, a safety note. A finished
  idea is logged as a normal activity. Every thing in the lists is used by at least one idea; a test checks this.

### 2.8 Economy & rewards

- One currency: **coins**. The balance is always the sum of the coin ledger (`coin_transaction`).
- Sources: activities, workouts, habits, quests, goals, level-ups and 24 badges, which pay once each.
- **IRL rewards shop:** the user creates rewards with a coin price ("Chocolate bar: 80", "1 h gaming: 200").
  Claiming one is on the honor system. Rewards can be one-time or repeatable.
- **Cosmetics shop:** 22 items in 10 slots (hat, face, neck, pet, plant, light, seat, shelf, rug, wall). Some need a level. All are
  bundled in the APK.
- Balance target: a consistent user earns ~100–150 coins a day. The constants are in `Economy.kt` and `Goals.kt`.

### 2.9 Avatar & room

- **Character creator:** 4 hair styles, hair, skin, outfit and trouser colors. One 43 × 79 pixel sprite per hair style is recolored by
  material (`AvatarArt.kt`), which keeps the APK small. Hats, face and neck items are drawn on top.
- **Room (book nook):** the painted 192 × 144 attic behind the character. Equipped furniture and the pet appear in it.

### 2.10 Coach ("Book Nook Coach", the owl)

| Tier | Engine | Online? | Status |
|---|---|---|---|
| 0 | **Rule-based coach** (`Coach.kt`): one piece of advice, four picked lessons, the lesson library and the training room | Lessons: on demand | Shipped |
| 1 | **On-device small LLM** | After a 0.5–1.5 GB download | **Not planned for now.** It would add 20–40 MB of native code per device type, against the "light" goal |
| 2 | **Bring your own API key**: Claude, OpenAI or Google Gemini write a lesson on request (`LlmClient` in `AiProviders.kt`) | Yes, opt-in | Shipped |

- API keys are encrypted with an AES-256-GCM key from the **Android Keystore**. They are never logged or backed up.
- Tier 2 is the only feature that sends anything about the player: the skill, its score, an optional note, whether practice should be easy or
  challenging, and what the player has for that skill (training equipment, or things at home). It goes only to the provider the player chose.
- AI lessons are saved on the phone and stay until the player deletes them with the trash can in the corner. The warning triangle next to it sends a
  report about a bad lesson to the developer's private Google Form (`LessonReporter.kt`). It is hidden until the form is set up, see [`PLAY_STORE.md`](PLAY_STORE.md).

### 2.10a Lesson library: downloaded on demand

41 lessons: basics and a next step for each of the 20 sub-stats, plus one extra. They are **not in the APK**:

- **Hosting:** Markdown files in this repository under `content/lessons/`. `manifest.json` lists every lesson
  with its id, sub-stat, level, summary, size, reading time and checksum. The app downloads them from the `main` branch, so **a merged
  lesson reaches every installed version** without a release. Lessons may only use Markdown that version 1.0 can show
  (checked by `LessonContentTest`).
- **On demand:** a lesson is downloaded the first time it's opened, and again when its text was improved since.
- **Automatic cleanup:** a lesson that hasn't been **opened for 7 days** is deleted, unless it's kept.
- **Settings → Lessons storage:** cleanup after 3 / 7 / 14 / 30 days or never, download all lessons (turns the cleanup off),
  delete downloaded lessons, storage used.
- The downloader sits behind the `TextFetcher` interface, so the files could move elsewhere later.

### 2.11 Widgets (Jetpack Glance)

| Widget | Size | Function |
|---|---|---|
| **Quick Log** | 3×1 | The three most used activities; one tap logs the usual amount |
| **Today's Quests** | 4×2 | Today's quests, and up to five habits to check off |
| **Character Card** | 2×2 | Avatar, level, XP bar and coins |
| **Stat Watch** | 4×1 | The five stats, with a highlight for fading ones |

The widgets use the same repository as the app. They refresh after every change and with the daily tick.

---

## 3. Technical architecture

### 3.1 Stack

| Concern | Choice | Why |
|---|---|---|
| Language | Kotlin 2.5 | Standard |
| UI | Jetpack Compose with a custom pixel-art design system | Fast iteration, custom drawing for parchment and wood frames |
| Pixel rendering | `FilterQuality.None`, integer scaling | Crisp pixels |
| Font | Pixelify Sans (OFL), edited so that no letters and digits look alike | Licensing, readability |
| Persistence | Room (SQLite) for the game, `SharedPreferences` for settings | Offline-first; the settings are few and small |
| DI | Manual `AppContainer` | The app is small; avoids a DI framework's build time and APK weight |
| Background | WorkManager (daily tick, reminders) | Doze-safe, survives reboot |
| Widgets | Jetpack Glance | Compose-like widget API |
| Networking | `HttpURLConnection`; the official Anthropic Java SDK for Claude | No extra library for a few simple requests |
| Secrets | AES-256-GCM key in the Android Keystore | Secure key storage |
| Sound | Synthesized in code (`Sfx.kt`) | No audio files |
| Tests | JUnit 4, Robolectric for Room and Compose, including screenshots of every screen | Runs on the JVM, no emulator needed in CI |
| Static analysis | Android Lint, warnings are errors | |
| Build tooling | Gradle 9.9, AGP 9.5 (built-in Kotlin), Compose BOM 2026.12 | Current stable |
| Min / compile / target SDK | minSdk 26 (Android 8.0), compileSdk 37.2, targetSdk 37 | |

### 3.2 Module layout

```
:app                 screens, navigation, widgets, workers, notifications, sound, AppContainer
                     flavors: github (update check on GitHub), play (Google Play updates)
:core:data           Room database, GameRepository, GoalEngine, LessonLibrary, AI clients,
                     API key store, settings, backup
:core:designsystem   pixel-art components, colors, font, avatar and room drawing, all art
:core:domain         game rules in plain Kotlin, no Android: stats, decay, XP, economy, goals,
                     tests, training, coach, cosmetics, badges
content/lessons      the lesson library (not part of the APK)
tools/art            turns reference images into game art
tools/lessons        updates the lesson manifest
```

`:app` uses all modules, `:core:data` and `:core:designsystem` use only `:core:domain`. Game rules are deterministic and easy to
test, and the balance can be tuned in one place.

### 3.3 Data model

Room database `level-up.db`, version 7 (`core/data/.../db/Entities.kt`). Every schema is exported to `core/data/schemas/`, and every migration
has a test.

| Table | Holds |
|---|---|
| `profile` | One row: name, birth year, sex, height, looks, total XP, highest rewarded level, hidden willpower, last tick |
| `sub_stat` | Value and baseline of each sub-stat |
| `category_activity` | When each category was last trained; drives decay |
| `habit` | Name, sub-stat, difficulty, streak, best streak, last completed day |
| `award` | Everything one activity, workout or habit check gave, so it can be undone exactly |
| `coin_transaction` | Coin ledger; the balance is its sum |
| `reward`, `redemption` | Real-life rewards and claims |
| `test_result`, `patience_event` | Test scores, and tests that were quit |
| `goal`, `claim` | Weekly and monthly goals, and what was paid for goals and quests |
| `stat_snapshot` | Core stats per day, for the trend charts |
| `inventory`, `achievement` | Owned cosmetics, unlocked badges |
| `lesson`, `lesson_progress` | Saved lessons, ticked practice tasks |
| `body_weight`, `equipment`, `workout`, `workout_set`, `routine`, `own_exercise`, `program`, `route_point`, `session` | Workouts, see [`WORKOUT_PLAN.md` §13](WORKOUT_PLAN.md#13-data) |
| `home_thing` | What else the player has at home, from the lists or in their own words |

Activities, tests, exercises, cosmetics and badges are defined in code, and their ids are stored. **Never rename an id.**

### 3.4 Backup & privacy

- All data stays on the device. **Export/import** as one JSON file (Storage Access Framework), because there is no cloud.
- Android's own backup includes the database, but neither the settings nor the API keys.
- Network use: update check (button), lesson list and lessons, AI requests with the player's own key, and reports about AI lessons. Details: [`PRIVACY.md`](PRIVACY.md).

### 3.5 Updates

- **GitHub build:** Settings → Check for updates asks for the latest public GitHub release, compares it with the installed
  version and offers the APK.
- **Play build:** the same button uses Google Play's in-app update API. Play downloads the update
  in the background, then the button becomes "Install and restart".

---

## 4. Art & audio

- **Pipeline:** AI-generated reference images ([`ART_PROMPTS.md`](ART_PROMPTS.md)) are turned into clean pixel art by the scripts in
  [`tools/art/`](../tools/art/README.md): exact pixel grid, transparent background, reduced palette, material maps for recoloring.
- **Assets:** `core/designsystem/src/main/assets/` with `avatar/`, `cosmetics/`, `room/`, `icons/` and `scenes/`. `ArtAssetsTest` checks them.
- **Sound:** coin, check and level-up effects are synthesized in code, with a switch in the settings. No music.
- **Licenses:** only original art. The font's license is in `licenses/`.

---

## 5. Roadmap

Each phase ended with a releasable APK built by CI on merge to `main`. Unticked items were left out on purpose or are ideas for later.

| Release | Date | Contents |
|---|---|---|
| 1.0.0 | 2026-12-21 | Phases 0 to 6 |
| 1.1.0 | 2026-12-21 | Art from the reference images |
| 1.2.0 | 2026-12-21 | Review fixes, fairer goals, repainted icons, scenes and room items |
| 1.3.0 | 2026-12-22 | 41 lessons, equipment room, training room |
| 1.3.1 | 2026-12-24 | Restore a backup on the first screen, clearer notes about scores and privacy, Play update fix |
| 1.4.0 | 2026-12-24 | Minimum age 13, report button for AI lessons (hidden until the form is set up) |
| 2.0.0 | 2026-12-27 | The workout app: [`WORKOUT_PLAN.md`](WORKOUT_PLAN.md). Home equipment and ideas for what to do with it |

### Phase 0: Foundations (week 1–2)
- [x] Development plan (this doc)
- [x] CI/CD: PR checks; build on merge to `main`; public release only on version change
- [x] Gradle project skeleton: version catalog, `:app`, `:core:domain`, `:core:designsystem`, Compose
- [x] Signing config reading CI secrets; `versionName`/`versionCode` from `version.properties`
- [x] Android lint in PR checks (warnings are errors)
- [x] Design system v0: parchment/wood/gold pixel frames, pixel button, stat bar, title banner, pixel font, code-defined sprites
- [x] Domain rules v0 with tests: 100-scale normalization, age/sex norm groups, sub-stats, decay, XP curve, hidden willpower & task prescription, version comparison
- [x] Character sheet v0 (avatar + expandable sub-stats) and Settings with **Check for updates**
- [ ] ktlint/detekt (Android Lint covers CI)
- [x] Room (KSP); manual DI instead of Hilt

### Phase 1: MVP "Character & Habits" ✅
- [x] Onboarding: name, birth year, sex (for norms), character creator (4 hair styles, hair/skin/outfit/trouser palettes)
- [x] Character sheet: avatar, level + XP bar, coins, stats with expandable sub-stats, decay warning card
- [x] Habits: create (stat/sub-stat + difficulty), check off / undo for today, streaks with coin multiplier, archive
- [x] Activity log: 32 built-in activities (27 at first) across all 20 sub-stats, amount entry with reward preview, undo for today
- [x] Training gains with daily diminishing returns per sub-stat
- [x] XP/level engine, level-up coin bonus (paid once per level), auditable coin ledger
- [x] Daily tick (WorkManager + on app open): decay with catch-up after days offline, streak breaking; idempotent
- [x] IRL reward shop: custom rewards, repeatable/one-time, claim with confirmation, history
- [x] JSON backup export/import (Storage Access Framework) + Android Auto Backup of the database
- [x] Tests: 60+ tests incl. Room repository tests and rendered screenshots of every screen
- [x] Notification settings (per kind on/off, pause): moved to phase 3 and done there

### Phase 2: Assessment ✅
- [x] Battery of 20 tests, exactly one per sub-stat, so any single sub-stat can be retested
- [x] Resumable: progress saved per test, free breaks between tests; quitting mid-test (with confirmation) → PatienceEvent and −2 hidden willpower
- [x] Physical (8): push-ups, squats 60 s, plank, wall sit, line hops 30 s, jumping jacks 60 s, reaction time (in-app), one-leg balance with eyes closed; guided timers and stopwatch with beeps
- [x] Quizzes (5 subjects × 20 questions, 10 per run, shuffled)
- [x] Procedural number patterns, ordering logic and word problems (verified by tests across 200 seeds); digit-span memory test
- [x] Creativity (alternate uses, 2 min); self-report check-ins for expression and social confidence (reverse-coded items)
- [x] Norm tables v1 (age- and sex-adjusted for physical tests) → 100-scale; a result re-anchors the sub-stat value and its decay baseline
- [x] Retest cooldowns: 7 days for physical tests, 3 for mental ones
- [x] Database v2 with a tested automatic migration from v1; backup format v2 includes results
- [ ] Grow the question bank to ≥ 60 per subject (content task, ongoing)
- [ ] Optional accelerometer rep counting (later)

### Phase 3: Goals, quests & widgets ✅
- [x] Weekly/monthly goal planner that appears whenever the week or month has no goal (weeks start Monday); suggestions aim at the weakest and fading stats, targets scaled by hidden willpower; custom goals (amount of an activity, or active days in a category)
- [x] Goal → daily quest: today's fair share of what's left; quests and goals pay coins (15 / 120 weekly / 500 monthly), reconciled on every change so undo takes rewards back; goals close as completed/failed when their period ends
- [x] Rewards follow ambition (v1.2.0): below about two average sessions a week, goals and quests pay proportionally less, so tiny goals can't be farmed; every suggested goal pays in full. Clearly beating (≥ 120 %) a full-size daily quest raises hidden willpower by 1.5, at most once a day; finishing a test raises it by 0.5. Push-up goals follow the measured maximum
- [x] Glance widgets: Quick Log (favorite activities, one tap), Today's Quests (tap habits to check off), Character Card, Stat Watch
- [x] Notifications: habit reminder (configurable hour), decay warnings, goal planning prompts; master on/off, pause for today or a week, per-kind toggles; Android 13 permission asked once
- [x] Stat trend charts: daily snapshots, 30-day sparklines per stat (small multiples, labelled)
- [x] Database v3 (goals, claims, snapshots) with a tested migration; backup format v3

### Phase 4: Cosmetics & coziness ✅
- [x] Final art from the reference images (v1.1.0): character sprite sheet (4 hairstyles, recolorable by material), the attic room, wizard hat and cat from the shop art, activity and tab icons, the owl coach scene, the app icon. Remaining cosmetics are drawn to match. Pipeline in `tools/art/`
- [x] Art pass (v1.2.0): an icon for every activity and stat, shop stall, gym, library and owl guide scenes from the reference images, repainted room items, clean recoloring, wooden walls, book pages for lessons, and a font whose digits and letters can't be mixed up
- [x] Cosmetic shop: 22 items (20 at first) in 10 slots, some level-gated; try-on previews; buying equips; one item per slot, tap to swap or take off
- [x] Book-nook room on the character sheet; equipped furniture and pet appear in it. The first version had 4 room tiers that grew with the level (attic → study → library → tower). v1.1.0 replaced them with one painted attic
- [x] Animations: idle avatar bob, pet bob, animated coin counter, level-up scroll with fanfare
- [x] Sound effects synthesized in code (coin, check, level-up), no audio files; toggle in Settings. Background music: not planned (would need audio assets)
- [x] 17 achievements/badges that pay coins once
- [x] Database v4 (inventory, achievements) with a tested migration; backup format v4

### Phase 5: AI coach ✅
- [x] Coach tab with the owl: rule-based advice (tier 0, offline): untested → assessment, fading stats, unfinished tests, weakest sub-stat, streak praise
- [x] Lesson library: 11 lessons in `content/lessons/` + `manifest.json`, served from this repository; downloaded when opened, removed after N days unread (3/7/14/30/never), "download all" (keeps forever), delete, storage used; pin to keep a lesson; cleanup runs with the daily tick
- [x] Lessons expanded (v1.3.0): 41 lessons, basics and a next step for each of the 20 sub-stats, with tips, safety notes, self-check questions and practice tasks. Ticks are saved and finish the lesson. The coach picks unfinished lessons by score. `tools/lessons/build_manifest.py` writes sizes, reading times and checksums; a saved lesson whose checksum changed is downloaded again. Lessons go live for all installed versions when they reach `main`, so they only use Markdown that v1.0 can show
- [x] Equipment room and training room (v1.3.0): the player ticks 18 kinds of equipment; workouts are built from about 120 exercises by equipment, measured level, hidden willpower and time (`core/domain/.../training/`), survive closing the app, and are logged as one activity that credits the skills trained. AI lessons for physical skills know the equipment too
- [x] Bring-your-own-key: Claude (official Anthropic Java SDK, server-side refusal fallbacks), OpenAI and Gemini (HTTPS); the model can be changed, defaults are in `AiProviders.kt`; keys encrypted with an Android Keystore AES-GCM key, excluded from backups; test-connection button
- [x] AI lessons pitched to the player's score and hidden willpower; what is sent is listed in §2.10 and `PRIVACY.md`
- [ ] On-device model (tier 1): **not shipped.** A local LLM runtime adds 20–40 MB of native code per ABI plus a 0.5–1.5 GB model download, which conflicts with the "lightweight" goal. The `LlmClient` interface makes it a drop-in later (e.g. MediaPipe LLM Inference) if wanted
- [ ] Fine-tune/LoRA dataset (stretch, depends on tier 1)
- [x] Database v5 (lessons) with a tested migration; backup format v5 (AI and pinned lessons). v6 adds lesson progress

### Phase 6: Polish & release ✅
- [x] Accessibility: 48 dp minimum touch targets on buttons and choices, larger color swatches, stat rows read as one item ("STR, 101"), descriptions for character/owl/room images, stats always labelled so color is never the only cue, text in sp (follows the system font size)
- [x] Localization scaffold: per-app language config (Android 13+), locale filtering, guide in `docs/LOCALIZATION.md`
- [x] Performance: APK size budget (25 MB) checked in CI; release APK 4.2 MB (v1.3.0); R8 + resource shrinking; `profileinstaller` installs the baseline profiles Compose/AndroidX ship. Measuring cold start needs a real device
- [x] Play Store: `github` and `play` flavors; the Play build uses Play in-app updates; CI builds a signed AAB for every release; `docs/PLAY_STORE.md` (listing, data safety, rating) and `docs/PRIVACY.md`
- [x] Version 1.0.0, released with the first signed APK

## 5b. What's left

**Needs the owner:**

1. **Try it on a real phone:** widgets, notifications, sounds, the layout around the front camera and how fast the app starts. All tests so far run on a computer.
2. **Google Play (2027):** follow [`PLAY_STORE.md`](PLAY_STORE.md).
3. **Keep a backup of the signing key** outside GitHub (§6). Without it, no update can be installed over an existing app.

**Known gaps:**

- Backup files don't include settings or a running workout.
- The body map waits for two pictures, see [`WORKOUT_PLAN.md`](WORKOUT_PLAN.md#16-still-open). Until then, muscles are written as chips.
- How exact GPS distances are has to be tried on a real phone.
- The report button for AI lessons stays hidden until its Google Form exists, see [`PLAY_STORE.md`](PLAY_STORE.md).

**Ideas for later:** at least 60 quiz questions per subject, counting reps with the phone's sensors, translations
([`LOCALIZATION.md`](LOCALIZATION.md)), EQ (§10).

---

## 6. CI/CD

Located in `.github/workflows/`:

| Workflow | Trigger | What it does |
|---|---|---|
| `pr-checks.yml` | Pull request → `main` | Unit tests + Android lint. **Does not build an APK.** |
| `release-apk.yml` | Push to `main` (a merged PR), or manual run | Runs tests and builds the release APK. If `VERSION_NAME` in `version.properties` has **no `vX.Y.Z` release yet**, it publishes a **public GitHub Release** with the signed APK attached. Otherwise nothing is published. |

**Releasing a new version:** bump `VERSION_NAME` in `version.properties` in your PR → merge → release `vX.Y.Z` appears,
and installed apps see it under Settings → Check for updates. `versionCode` is derived as
`MAJOR*10000 + MINOR*100 + PATCH`.

**Signing is required for releases** (set up since 1.0.0). Android only installs an update when it is signed with the same key as the
installed app, so the workflow refuses to publish a release without the signing secrets. Create the key once and keep a
backup outside GitHub (losing it means users must uninstall to update):

```bash
keytool -genkeypair -v -keystore release.jks -alias levelupirl \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks   # → ANDROID_KEYSTORE_BASE64
```

Repository → Settings → Secrets and variables → Actions:

| Secret | Content |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | output of `base64 -w0 release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | `levelupirl` (or your alias) |
| `ANDROID_KEY_PASSWORD` | key password |

For Google Play, give the same key to Play App Signing as the app signing key, so that installed GitHub versions can update from
Play (see [`PLAY_STORE.md`](PLAY_STORE.md)).

**Branch protection (recommended):** protect `main`, require PRs and require `PR Checks` to pass.

## 7. Testing

All tests run on the JVM, on every pull request and again on `main`.

| What | How |
|---|---|
| Game rules (`:core:domain`) | Plain unit tests: scale, decay, XP, economy, goals, tests, generators, workouts, coach |
| Game actions (`:core:data`) | Real Room database in memory with a fake clock: awards, undo, catch-up after days offline, goals, shop, lessons, backup |
| Database upgrades | `MigrationTest` for every version since 1 |
| AI clients | Claude against a local mock server; reading the answers of OpenAI and Gemini |
| Lessons | `LessonContentTest`: manifest, checksums, structure, names used in practice tasks |
| Art | `ArtAssetsTest`: sizes, one icon per activity, material maps |
| Screens | `ScreensRenderTest`: opens the screens with Robolectric, taps through important flows and saves screenshots to `app/build/screenshots/` |

**Not covered by automatic tests:** the widgets, the background workers, real notifications, sounds, and updating through the real Google Play (tested only
against Google's stand-in). These
need a phone.

---

## 8. Risks & mitigations

| Risk | Mitigation |
|---|---|
| Self-reported physical tests are inaccurate/cheatable | It's the user's own journey; cooldowns, plausibility caps, later sensor-assisted counting |
| Norm data quality (what is "average" for push-ups, quizzes?) | Start with published fitness norms + calibrated question difficulty, keep tables versioned and adjustable |
| App size vs "lightweight" | Lessons are downloaded on demand; no on-device LLM; CI stops a release over 25 MB |
| Degradation feels punishing | Grace period, decay floor, warnings before decay; notifications can be paused but decay cannot |
| "Fully offline" vs online features | Everything core works offline. Online use is limited to the update check, lessons and AI with the player's own key |
| Pixel art workload | Reference images turned into game art by scripts, one recolorable sprite per hair style, a small item catalog that can grow |
| Copyright/IP | Original art & names. IQ-style puzzles are procedurally generated, never copied from real tests |

---

## 9. Decisions log

| # | Question | Decision |
|---|---|---|
| 1 | Separate creativity stat? | No. **CHA = Charisma & Creativity.** Every stat has expandable sub-stats. |
| 2 | Willpower visible? | **Hidden.** Scales task intensity from 80 % to 97 % of the player's max (2.3a). |
| 3 | Physical norms | **Age- and sex-adjusted.** |
| 4 | Vacation mode | **None.** Notifications can be paused or turned off instead. |
| 5 | Public builds | **Only releases are public**, published when the version changes. There is an in-app "Check for updates" button. |
| 6 | Distribution | GitHub releases now, **Play Store in 2027**. |
| 7 | Lessons | **Downloaded on demand**, removed after 7 days unviewed (configurable), with an option to download all and keep them forever. |
| 8 | EQ stat | **Dropped for now**, possible later feature (§10). |
| 9 | On-device AI model | **Not shipped**, it conflicts with a light app (2.10). |
| 10 | Workouts | A complete workout app inside the game, built from the **equipment the player picks**. All of it in one release, 2.0.0. |
| 11 | Minimum age | **13**, checked by date of birth when a character is created. Only the year is saved. |
| 12 | Reports about AI lessons | Go to a **private Google Form**, sent from inside the app. |
| 13 | Calories | An estimate, only with a weight the player enters voluntarily. **No rewards and no goals** for calories or weight. |
| 14 | Things at home | One place for everything, **split into sections and groups**. A pen and a notebook always count as available. |

---

## 10. Possible later features

### EQ (Emotional Intelligence) stat
Removed from the first release to keep scope down. A full implementation existed in commit `81bd978`
(Phase 2) and can be restored from git history:
- Sub-stats: Self-awareness · Empathy · Emotion recognition · Self-regulation
- Tests: self-awareness check-in (self-report), empathy and staying-calm situational-judgment scenarios,
  pixel-face emotion recognition
- Activities: journaling (self-awareness), meditation (self-regulation), emotion-reading exercises, volunteering (empathy)
- Data: removed sub-stat names are ignored when loading, and habits that trained them keep paying coins and XP
  (`subStatOrNull`), so the stat can return without a migration problem.

