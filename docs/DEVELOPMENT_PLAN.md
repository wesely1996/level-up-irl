# Level Up IRL — Development Plan

> An offline-first, lightweight Android app that turns real-life self-improvement
> (exercise, learning, creativity, emotional growth) into a cozy pixel-art RPG.
> Your avatar's stats mirror *you*: they grow when you train and fade when you don't.

---

## 1. Product vision

| Pillar | What it means |
|---|---|
| **Honest stats** | Stats come from real assessments, not just checkbox spam. 100 = the average adult in every stat. No upper cap. |
| **Use it or lose it** | Stats slowly degrade if their category is neglected, the same way real fitness and skills do. |
| **Cozy, not grindy** | "Book nook" aesthetic: warm wood, candle light, bookshelves, plants, parchment UI, combined with D&D-style character sheets and leveling. |
| **Offline & light** | Everything works without internet. Small APK target (< 25 MB without the optional AI model). No accounts, no ads, no tracking. |
| **Rewards that matter** | Coins earned in-app buy real-life treats the user defines ("30 min gaming" = 150 coins) and cosmetic items for the avatar and the room. |

**Visual reference:** the attached 4-screen mockup (Character Sheet, Daily Quests & Habits,
Testing screen, Book Nook AI Coach). **Feature references:** Habitica (habits/dailies/to-dos,
gold → rewards, custom rewards) and Gamify (life-RPG stats and leveling). We take
inspiration from their mechanics only. All art, names and content are original.

---

## 2. Core game design

### 2.1 Stats

Six core stats (taken from the mockup) and one hidden or secondary stat:

| Stat | Domain | Raised by | Measured by (assessment) |
|---|---|---|---|
| **STR** Strength | Muscular strength & endurance | Workouts, push-ups, lifting | Push-ups (max reps), squats (60 s), plank hold |
| **DEX** Dexterity | Agility, coordination, cardio, reaction | Running, sports, dance, yoga | Jumping jacks (60 s), reaction-time taps, balance hold |
| **INT** Intelligence | Knowledge & learning | Reading, courses, studying | Multi-subject quizzes (science, history, geography, language, math) |
| **WIS** Wisdom | Reasoning, logic, problem solving | Puzzles, chess, coding, riddles | Pattern/matrix puzzles, sequences, working-memory (digit span) |
| **CHA** Charisma | Creativity & expression | Drawing, music, writing, socializing | Divergent-thinking prompts (alternate uses), self-report questionnaire |
| **EQ** Emotional Intelligence | Self-awareness, empathy, regulation | Journaling, meditation, mindful practice | Emotion recognition (pixel faces), situational-judgment scenarios |
| **WIL** Willpower *(secondary)* | Patience & follow-through | Completing tests, streaks, finishing goals | Derived from behavior (see 2.3) |

> Open question: should creativity get its own stat (CRE) instead of sharing CHA?
> The data model below supports adding stats without migrations of existing values.

### 2.2 The 100-point scale

Every stat is a **normalized score on an IQ-style scale**:

```
stat = 100 + 15 × z
z    = (raw_result − population_mean) / population_sd
```

- `population_mean` and `population_sd` come from bundled **norm tables** (JSON), and
  physical norms are segmented by age band and sex (optional; the user can skip it for unisex norms).
- 100 = average adult, 115 = top ~16 %, 130 = top ~2 %. **No upper cap**: a stat keeps climbing
  through training XP even after the norm curve flattens.
- Floor is 1.
- Each stat is a mix of **assessed baseline** and **trained progress**:
  `current = baseline + trainedBonus − decay`. A retest re-anchors the baseline.
- Disclaimer in-app: these are game approximations and not clinical IQ/EQ or medical fitness measures.

### 2.3 Assessment ("Quick Start Check")

- A **battery of independent tests** grouped by stat. The user can **take a break between any
  two tests**: progress is persisted after every completed test, and the app resumes there later.
- **Quitting mid-test** (leaving a running test, not resting between tests) is recorded as a
  `PatienceEvent`. It lowers WIL slightly and is shown kindly ("Patience is a stat too. Try finishing
  the next one!"). The warning on screen 3 of the mockup describes this rule before every test.
- Physical tests: guided timer + self-reported count (phase 1); optional accelerometer rep
  counting (phase 2+).
- Quiz/puzzle content is an **offline bundled question bank** (JSON, versioned). Matrix and sequence
  puzzles are **procedurally generated**, so the bank does not run out and we use no copyrighted test material.
- **Retest:** any single test can be retaken (cooldown, e.g. 7 days per test for physical, 3 days
  for mental, so that it can't be farmed). A better result boosts that stat's baseline.

### 2.4 Progression & XP

- **Character level** comes from total XP (curve: `xpForLevel(n) = 50 × n^1.6`, tunable).
- Activities give XP and stat points (example: 30 min reading = +15 XP, +2 INT progress).
- Stat progress points convert into stat increases with diminishing returns per day,
  so that logging 10 hours of push-ups in one day can't be exploited.

### 2.5 Degradation ("use it or lose it")

- Each stat has a **category** (Physical: STR/DEX, Mental: INT/WIS, Creative/Social: CHA/EQ).
- Grace period: **2 days** with no activity in the stat's category.
- After that: `−1` per day (scaled by how far the stat is above baseline), applied once per day by a
  `WorkManager` job (`DailyTickWorker`). The job also runs on app open to catch up, because it must work offline and survive reboots.
- **Decay floor**: a stat never decays below 90 % of its last assessed baseline (realistic detraining).
- **Early warning** card ("STR falling −1 in 2 days, do push-ups!"), as on screen 2 of the mockup, plus an optional notification.

### 2.6 Goals & quests

- **Monthly goal:** chosen on the 1st (or on first open of the month). **Weekly goal:** chosen every week
  (configurable week start). The app blocks with a cozy "Plan your week" scroll until one is set.
- Goals come from templates ("Read 4 books", "50 push-ups in one set") or are user-defined.
  The AI coach can suggest them based on the weakest/most-decaying stats.
- Goals generate **quests** (daily/weekly sub-tasks). Completing quests → coins + XP.

### 2.7 Habits & activity log

- Habit types: **positive** (do it, e.g. "Drink water"), **negative** (avoid it, e.g. "No doomscrolling"), **daily** (scheduled days),
  **counted** (e.g. "50 push-ups", partial progress allowed).
- Each habit maps to one or more stats with weights (Workout → STR 70 % / DEX 30 %).
- Free-form **activity log**: "I read for 45 min", picked from a catalog of activities that each have
  a stat mapping. Custom activities are allowed.
- Streaks give a coin multiplier (×1.0 → ×1.5 at 30 days).

### 2.8 Economy & rewards

- One currency: **Coins** (gold-coin pixel sprite).
- Sources: habits, quests, goals, streak milestones, assessments, level-ups.
- **IRL rewards shop:** the user creates rewards with a coin price ("Chocolate bar – 80", "1 h gaming – 200").
  Buying one logs a redemption. It is honor-system and can be one-time or repeatable.
- **Cosmetic shop:** avatar outfits, hairstyles, accessories, pets, room furniture and decorations for the book-nook room.
  Some items are level-gated. All are bundled in the APK (no downloads).
- Balance targets: a consistent user earns ~100–150 coins/day. Economy constants live in one
  `EconomyConfig` so they can be tuned without code spelunking.

### 2.9 Avatar & room

- **Character creator:** body type, skin tone, hair style/color, eyes, outfit, accessory, made of layered 32×32
  (×4–6 upscale) sprites with palette swaps to keep the APK small.
- **Room (book nook):** the character sheet's background is the player's room. Furniture bought in
  the shop appears in it. The room evolves with level (tiny attic → cozy library tower).

### 2.10 AI coach ("Book Nook Coach", the owl wizard)

Three tiers. The app must be fully functional at tier 0:

| Tier | Engine | Online? | Use |
|---|---|---|---|
| 0 | **Rule-based coach**: templated goal suggestions, a curated offline lesson library (markdown) per stat | No | Default, always available |
| 1 | **On-device small LLM**: optional download (~0.5–1.5 GB) of a quantized open-weight small model (Gemma-class 1–2B) run via MediaPipe LLM Inference or llama.cpp (JNI), optionally fine-tuned/LoRA'd on coaching + lesson data | No (after download) | Personalized goals, short lessons, quiz generation |
| 2 | **Bring-your-own API key**: Anthropic Claude, OpenAI, Google Gemini (pluggable `LlmProvider`) | Yes (opt-in) | Highest-quality lessons, faster generation |

- API keys are stored with **Android Keystore-backed encryption**. They are never logged or exported in backups.
- Tier 2 is the **only** network feature. The `INTERNET` permission is used solely by it, and it is clearly labeled.
- All tiers implement one interface: `CoachEngine { suggestGoals(), generateLesson(stat, level), explainResult() }`.
- Generated lessons are cached locally so they can be re-read offline.
- The model is **not bundled in the APK**. It is downloaded from inside the app on demand (or sideloaded from a file), so the APK stays light.

### 2.11 Widgets (Jetpack Glance)

| Widget | Size | Function |
|---|---|---|
| **Quick Log** | 2×1 | Tap → choose a habit/activity → logged without opening the app |
| **Today's Quests** | 4×2 | Checklist of today's habits/quests, check them off from the home screen |
| **Character Card** | 2×2 | Avatar + level + XP bar + coin count |
| **Stat Watch** | 4×1 | Six mini stat bars, decay warning highlight |

The widgets read from the same Room database through a repository, and they refresh on data change and on the daily tick.

---

## 3. Technical architecture

### 3.1 Stack

| Concern | Choice | Why |
|---|---|---|
| Language | Kotlin 2.x | Standard |
| UI | Jetpack Compose + custom pixel-art design system | Fast iteration, custom drawing for parchment/wood frames |
| Pixel rendering | `FilterQuality.None`, integer scaling, 9-patch-style frame composables | Crisp pixels |
| Font | Open-licensed pixel font (e.g. *Pixelify Sans*, OFL) | Licensing |
| Persistence | Room (SQLite) + DataStore (prefs) | Offline-first |
| DI | Hilt | Standard for Android, Glance/WorkManager integration |
| Background | WorkManager (daily tick, reminders) | Doze-safe, survives reboot |
| Widgets | Jetpack Glance | Compose-like widget API |
| On-device AI | MediaPipe LLM Inference API (fallback: llama.cpp via JNI) | Runs small models on device |
| Networking (BYOK only) | Ktor client or OkHttp | Small |
| Secrets | Android Keystore + `EncryptedSharedPreferences`/Tink | Secure key storage |
| Tests | JUnit5, Turbine, Robolectric, Compose UI tests, Paparazzi (screenshot) | |
| Static analysis | Android Lint, ktlint, detekt | |
| Min / target SDK | minSdk 26 (Android 8.0), target latest stable | Covers ~97 % of devices, Glance needs ≥ 23 |

### 3.2 Module layout

```
:app                      — entry point, navigation, DI wiring
:core:model               — pure Kotlin domain models (Stat, Habit, Goal, Quest, Reward, Item…)
:core:domain              — use-cases & game rules (StatCalculator, DecayEngine, Economy, XpCurve) — 100 % unit tested
:core:data                — Room DB, DAOs, repositories, DataStore, norm tables & question bank loaders
:core:designsystem        — pixel-art theme, frames, buttons, bars, fonts, sprite renderer
:feature:onboarding       — character creator, intro
:feature:assessment       — test battery, test runners, resume/patience logic
:feature:charactersheet   — stats, room, avatar
:feature:quests           — habits, activity log, goals, quests
:feature:shop             — IRL rewards + cosmetics
:feature:coach            — AI coach UI, lessons
:ai                       — CoachEngine interface, RuleBasedCoach, OnDeviceLlmCoach, RemoteLlmCoach(providers)
:widgets                  — Glance widgets
```

Game rules live in `:core:domain` as pure Kotlin with no Android dependencies. They are deterministic and easy to test, and the balance can be tuned in one place.

### 3.3 Data model (initial)

```
Profile(id, name, birthYear?, sex?, createdAt, level, xp, coins, weekStartDay)
AvatarConfig(profileId, bodyId, skinPalette, hairId, hairPalette, eyesId, outfitId, accessoryId)
StatValue(statId, baseline, trainedBonus, decay, lastActivityAt, lastAssessedAt)
StatHistory(statId, value, at)                         — for trend charts
AssessmentSession(id, startedAt, completedAt?)
TestResult(id, sessionId?, testId, rawScore, normalizedScore, startedAt, completedAt?, abandoned)
PatienceEvent(id, testId, at)
Activity(id, name, icon, statWeights[json], xpPerUnit, unit)  — catalog + custom
Habit(id, name, type, schedule, target, statWeights, coinReward, streak, archived)
HabitLog(id, habitId, at, amount)
ActivityLog(id, activityId, at, amount, note)
Goal(id, period[WEEK|MONTH], periodStart, title, target, progress, status, statFocus)
Quest(id, goalId?, title, due, coinReward, xpReward, done)
Reward(id, title, icon, price, repeatable)
RewardRedemption(id, rewardId, at, price)
ShopItem(id, slot, spriteId, price, levelRequired)       — bundled catalog
Inventory(itemId, ownedAt, equipped)
Lesson(id, statId, source[RULE|LOCAL_AI|REMOTE_AI], title, markdown, createdAt)
CoinTransaction(id, amount, reason, refId, at)           — auditable ledger
```

### 3.4 Backup & privacy

- All data stays on device. **Export/import** a JSON backup file (via the Storage Access Framework) from the start, because there is no cloud.
- Android Auto Backup is enabled for the DB but excludes the encrypted API keys.

---

## 4. Art & audio pipeline

- Tooling: Aseprite (or LibreSprite) → PNG sprite sheets → `assets/sprites/` + JSON atlas.
- Base grid: UI frames 16 px tiles, avatar 32×32, room 160×144 scene upscaled by integer factor.
- Palette: one shared ~32-color warm palette (wood browns, parchment, candle amber, plant greens, stat colors from the mockup).
- Sources: original art, or CC0 packs only (track licenses in `ASSETS_LICENSES.md`).
- Audio (optional, phase 4): soft chiptune/lo-fi loops, page-turn & coin SFX, all CC0/original. Muted by default in widgets.

---

## 5. Roadmap

Each phase ends with a releasable APK built by CI on merge to `main`.

### Phase 0: Foundations (week 1–2)
- [x] Development plan (this doc)
- [x] CI/CD: PR checks + release APK build on merge to `main`
- [ ] Gradle project skeleton (version catalog, modules above, Hilt, Compose, Room)
- [ ] Signing config reading CI secrets, `versionCode` from CI run number
- [ ] ktlint/detekt/lint wired into PR checks
- [ ] Design system v0: parchment frame, wood panel, pixel button, stat bar, pixel font

### Phase 1: MVP "Character & Habits" (week 3–6)
- [ ] Onboarding + character creator (limited parts)
- [ ] Character sheet screen (stats, level, XP, room background)
- [ ] Habits CRUD + activity log + stat mapping
- [ ] XP/level/coins engine + coin ledger
- [ ] Daily tick worker: streaks, decay engine, decay warnings
- [ ] Custom IRL rewards shop
- [ ] JSON backup export/import

### Phase 2: Assessment (week 7–10)
- [ ] Test framework: resumable battery, break between tests, abandonment → PatienceEvent
- [ ] Physical tests (timer + self report)
- [ ] Quiz engine + offline question bank v1 (≥ 300 questions across 5 subjects)
- [ ] Procedural pattern/sequence puzzles, digit span, reaction time
- [ ] EQ: emotion recognition + situational judgment
- [ ] Norm tables + normalization to the 100 scale
- [ ] Single-test retest with cooldowns

### Phase 3: Goals, quests & widgets (week 11–13)
- [ ] Weekly/monthly goal picker with forced period prompts
- [ ] Goal → quest generation
- [ ] Glance widgets: Quick Log, Today's Quests, Character Card, Stat Watch
- [ ] Notifications/reminders (habit reminders, decay warnings, goal prompts)
- [ ] Stat trend charts

### Phase 4: Cosmetics & coziness (week 14–16)
- [ ] Cosmetic shop + inventory + equip
- [ ] Room decoration, room evolution by level
- [ ] Animations (idle avatar, coin burst, level-up scroll), SFX/music
- [ ] Achievements/badges

### Phase 5: AI coach (week 17–22)
- [ ] `CoachEngine` interface + rule-based coach + offline lesson library
- [ ] BYOK providers (Claude / OpenAI / Gemini), secure key storage, provider settings screen
- [ ] On-device model: download manager, MediaPipe runtime, prompt templates, lesson caching
- [ ] Fine-tune/LoRA dataset & evaluation for coaching tone and lesson quality (stretch)

### Phase 6: Polish & release (week 23+)
- [ ] Accessibility (TalkBack labels, scalable text that respects pixel grid, color-blind safe stat colors)
- [ ] Localization scaffold
- [ ] Performance: APK size budget check in CI, baseline profiles, cold start < 1 s
- [ ] Play Store listing (AAB build job), privacy policy (no data collected)

---

## 6. CI/CD

Located in `.github/workflows/`:

| Workflow | Trigger | What it does |
|---|---|---|
| `pr-checks.yml` | Pull request → `main` | Unit tests + lint. **Does not build an APK.** |
| `release-apk.yml` | Push to `main` (i.e. a merged PR), or manual dispatch | Builds a signed release APK when signing secrets exist, otherwise an installable debug APK, uploads it as a workflow artifact and publishes a GitHub pre-release with the APK attached. |

Both workflows skip cleanly while no Gradle project exists yet (phase 0).

**Signing secrets** (Settings → Secrets and variables → Actions):

| Secret | Content |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |

The app's `build.gradle.kts` must read these from environment variables:

```kotlin
signingConfigs {
    create("release") {
        val ks = System.getenv("ANDROID_KEYSTORE_PATH")
        if (ks != null) {
            storeFile = file(ks)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
        }
    }
}
buildTypes {
    release {
        isMinifyEnabled = true
        isShrinkResources = true
        if (System.getenv("ANDROID_KEYSTORE_PATH") != null) {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
defaultConfig {
    versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
}
```

**Branch protection (recommended):** protect `main`, require PRs and require `pr-checks` to pass.

---

## 7. Testing strategy

- **Domain rules** (normalization, decay, economy, XP curve, streaks): exhaustive unit tests with a fake clock.
- **Repositories/DAO**: Room in-memory tests.
- **UI**: Compose UI tests for critical flows (assessment resume/abandon, buying a reward), Paparazzi screenshots for the design system.
- **Workers**: WorkManager test driver for the daily tick, including multi-day catch-up after the device was off.
- **Widgets**: Glance unit tests for state → UI.

---

## 8. Risks & mitigations

| Risk | Mitigation |
|---|---|
| Self-reported physical tests are inaccurate/cheatable | It's the user's own journey; cooldowns, plausibility caps, later sensor-assisted counting |
| Norm data quality (what is "average" for push-ups, quizzes?) | Start with published fitness norms + calibrated question difficulty, keep tables versioned and adjustable |
| On-device LLM size vs "lightweight" | Model is an optional download and never in the APK; the rule-based coach is always there |
| Degradation feels punishing | Grace period, decay floor, warnings before decay, "vacation mode" to pause decay |
| "Fully offline" vs BYOK AI | BYOK is strictly opt-in, clearly the only online feature |
| Pixel art workload | Layered sprites + palette swaps, CC0 starter packs, ship small item catalog and grow it |
| Copyright/IP | Original art & names. IQ-style puzzles are procedurally generated, never copied from real tests |

---

## 9. Open questions for the product owner

1. Separate **CRE** (creativity) stat, or keep creativity under CHA?
2. Should **WIL/Patience** be a visible 7th stat or a hidden modifier?
3. Age/sex-adjusted physical norms (more accurate) or unisex (simpler, more private)?
4. Vacation/sick mode that pauses decay: yes/no and how often?
5. Should the CI pre-release on every merge be public on GitHub Releases, or only a workflow artifact?
6. Distribution: Play Store, F-Droid, or GitHub-only APK?
