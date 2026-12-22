# Level Up IRL — Development Plan

> An offline-first, lightweight Android app that turns real-life self-improvement
> (exercise, learning, creativity) into a cozy pixel-art RPG.
> Your avatar's stats mirror *you*: they grow when you train and fade when you don't.

---

## 1. Product vision

| Pillar | What it means |
|---|---|
| **Honest stats** | Stats come from real assessments, not just checkbox spam. 100 = the average adult in every stat. No upper cap. |
| **Use it or lose it** | Stats slowly degrade if their category is neglected, the same way real fitness and skills do. |
| **Cozy, not grindy** | "Book nook" aesthetic: warm wood, candle light, bookshelves, plants, parchment UI, combined with D&D-style character sheets and leveling. |
| **Offline & light** | Everything works without internet. The release APK is ~1 MB today; the budget is < 25 MB. Lessons and the optional AI model are downloaded on demand. No accounts, no ads, no tracking. |
| **Rewards that matter** | Coins earned in-app buy real-life treats the user defines ("30 min gaming" = 150 coins) and cosmetic items for the avatar and the room. |

**Visual reference:** the attached 4-screen mockup (Character Sheet, Daily Quests & Habits,
Testing screen, Book Nook AI Coach). **Feature references:** Habitica (habits/dailies/to-dos,
gold → rewards, custom rewards) and Gamify (life-RPG stats and leveling). We take
inspiration from their mechanics only. All art, names and content are original.

---

## 2. Core game design

### 2.1 Stats

Five visible core stats (from the mockup, without EQ, which is a possible later feature, see §10) plus one **hidden** stat. Each core stat breaks
down into **sub-stats**: tapping a stat on the character sheet expands its breakdown. A core stat is the
weighted mean of its sub-stats (implemented: `core/domain/.../stats/Stat.kt`).

| Stat | Domain | Raised by | Measured by (assessment) |
|---|---|---|---|
| **STR** Strength | Muscular strength & endurance | Workouts, push-ups, lifting | Push-ups (max reps), squats (60 s), plank hold |
| **DEX** Dexterity | Agility, coordination, cardio, reaction | Running, sports, dance, yoga | Jumping jacks (60 s), reaction-time taps, balance hold |
| **INT** Intelligence | Knowledge & learning | Reading, courses, studying | Multi-subject quizzes (science, history, geography, language, math) |
| **WIS** Wisdom | Reasoning, logic, problem solving | Puzzles, chess, coding, riddles | Pattern/matrix puzzles, sequences, working-memory (digit span) |
| **CHA** Charisma & Creativity | Creativity, expression, social confidence | Drawing, music, writing, socializing | Divergent-thinking prompts (alternate uses), self-report questionnaire |
| **WIL** Willpower *(hidden)* | Patience & follow-through | Pushing past prescribed targets, finishing tests | Derived from behavior (see 2.3a) |

**Sub-stats:**

| Stat | Sub-stats |
|---|---|
| STR | Upper body · Lower body · Core · Muscular endurance |
| DEX | Agility · Cardio endurance · Reaction time · Balance & flexibility |
| INT | Science · History · Geography · Language & literature · Mathematics |
| WIS | Logic · Pattern recognition · Working memory · Problem solving |
| CHA | Creativity · Expression · Social confidence |

Each assessment test and each activity feeds one or more **sub-stats**. Core stats are never stored, only computed.

### 2.2 The 100-point scale

Every stat is a **normalized score on an IQ-style scale**:

```
stat = 100 + 15 × z
z    = (raw_result − population_mean) / population_sd
```

- `population_mean` and `population_sd` come from bundled **norm tables** (JSON), and
  physical norms are segmented by **age band and sex** (asked during onboarding). Mental tests use one adult norm.
- 100 = average adult, 115 = top ~16 %, 130 = top ~2 %. **No upper cap**: a stat keeps climbing
  through training XP even after the norm curve flattens.
- Floor is 1.
- Each stat is a mix of **assessed baseline** and **trained progress**:
  `current = baseline + trainedBonus − decay`. A retest re-anchors the baseline.
- Disclaimer in-app: these are game approximations and not clinical IQ or medical fitness measures.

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

### 2.3a Willpower (hidden)

Willpower is **never shown** to the player. It sets how close to their limit generated tasks are, and
every task aims to maximize improvement (progressive overload):

| Willpower | Task intensity | Example (max 20 push-ups) |
|---|---|---|
| Low (≤ 70) | 80 % of measured max, 4 sets | 4 × 16 |
| Average (100) | ~87 %, 3 sets | 3 × 17 |
| High (≥ 145) | up to 97 %, 3 sets | 3 × 19 |

- The same scaling applies to time-based tasks (plank seconds, reading minutes) and to quiz/puzzle difficulty.
- **Raising it:** beat the prescribed target on every set ("push past the cap") → +1.5 WIL.
- **Lowering it:** quitting in the middle of a test → −2 WIL. Breaks *between* tests are free.
- A small weekly overload (+2 %/week since the last assessment, up to +12 %) keeps the stimulus growing; it never exceeds the player's measured max.
- Implemented and tested in `core/domain/.../willpower/Willpower.kt`.

### 2.4 Progression & XP

- **Character level** comes from total XP (curve: `xpForLevel(n) = 50 × n^1.6`, tunable).
- Activities give XP and stat points (example: 30 min reading = +15 XP, +2 INT progress).
- Stat progress points convert into stat increases with diminishing returns per day,
  so that logging 10 hours of push-ups in one day can't be exploited.

### 2.5 Degradation ("use it or lose it")

- Each stat has a **category** (Physical: STR/DEX, Mental: INT/WIS, Creative/Social: CHA).
- Grace period: **2 days** with no activity in the stat's category.
- After that: `−1` per day (scaled by how far the stat is above baseline), applied once per day by a
  `WorkManager` job (`DailyTickWorker`). The job also runs on app open to catch up, because it must work offline and survive reboots.
- **Decay floor**: a stat never decays below 90 % of its last assessed baseline (realistic detraining).
- **Early warning** card ("STR falling −1 in 2 days, do push-ups!"), as on screen 2 of the mockup, plus an optional notification.
- **No vacation mode.** Decay always applies. The player can **pause notifications** (for 1 day / 1 week / until turned back on)
  or **turn them off** entirely, per category (habit reminders, decay warnings, goal prompts).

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
| 0 | **Rule-based coach**: templated goal suggestions + the curated lesson library (see 2.10a) | No (lessons: on demand) | Default, always available |
| 1 | **On-device small LLM**: optional download (~0.5–1.5 GB) of a quantized open-weight small model (Gemma-class 1–2B) run via MediaPipe LLM Inference or llama.cpp (JNI), optionally fine-tuned/LoRA'd on coaching + lesson data | No (after download) | Personalized goals, short lessons, quiz generation |
| 2 | **Bring-your-own API key**: Anthropic Claude, OpenAI, Google Gemini (pluggable `LlmProvider`) | Yes (opt-in) | Highest-quality lessons, faster generation |

- API keys are stored with **Android Keystore-backed encryption**. They are never logged or exported in backups.
- Tier 2 is the only feature that sends player content (prompts) online, and only to the provider the player chose. It is clearly labeled. Other network use is limited to downloads (see 3.4).
- All tiers implement one interface: `CoachEngine { suggestGoals(), generateLesson(stat, level), explainResult() }`.
- Generated lessons are cached locally so they can be re-read offline.
- The model is **not bundled in the APK**. It is downloaded from inside the app on demand (or sideloaded from a file), so the APK stays light.

### 2.10a Lesson library: downloaded on demand

The curated lessons are **not bundled in the APK**, to keep it light:

- **Hosting:** lesson packs (markdown + small images) live in this repository under `content/lessons/`
  and are published as versioned files that the app downloads over HTTPS. A `manifest.json` lists every lesson
  with its id, stat/sub-stat, level, size and hash. The source sits behind a `LessonSource` interface, so it can move to
  Google Drive or a CDN later without app changes. A public GitHub host is recommended over Google Drive: Drive direct
  links are rate-limited and show a virus-scan page for larger files.
- **On demand (default):** a lesson is downloaded the first time it is opened, then cached on the device.
- **Automatic cleanup:** a cached lesson that hasn't been **viewed for 7 days** is deleted by the daily worker.
- **Settings → Lessons storage:**
  - *Cleanup after:* 3 / 7 (default) / 14 / 30 days, or *Never*.
  - *Download all lessons* (shows total size) → keeps everything offline forever and turns cleanup off.
  - *Delete downloaded lessons* + current storage used.
- AI-generated lessons (tier 1 and 2) are stored locally and follow the same cleanup rule, unless the player pins them.

### 2.11 Widgets (Jetpack Glance)

| Widget | Size | Function |
|---|---|---|
| **Quick Log** | 2×1 | Tap → choose a habit/activity → logged without opening the app |
| **Today's Quests** | 4×2 | Checklist of today's habits/quests, check them off from the home screen |
| **Character Card** | 2×2 | Avatar + level + XP bar + coin count |
| **Stat Watch** | 4×1 | Five mini stat bars, decay warning highlight |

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
| DI | Manual `AppContainer` | The app is small; avoids a DI framework's build time and APK weight. Revisit if the graph grows |
| Background | WorkManager (daily tick, reminders) | Doze-safe, survives reboot |
| Widgets | Jetpack Glance | Compose-like widget API |
| On-device AI | MediaPipe LLM Inference API (fallback: llama.cpp via JNI) | Runs small models on device |
| Networking (BYOK only) | Ktor client or OkHttp | Small |
| Secrets | Android Keystore + `EncryptedSharedPreferences`/Tink | Secure key storage |
| Tests | JUnit 4, Robolectric (Room + Compose), screenshot rendering via Robolectric native graphics | Runs on the JVM, no emulator needed in CI |
| Static analysis | Android Lint, ktlint, detekt | |
| Build tooling | Gradle 9.9, AGP 9.5 (built-in Kotlin), Kotlin 2.5, Compose BOM 2026.12 | Current stable |
| Min / compile / target SDK | minSdk 26 (Android 8.0), compileSdk 37.2, targetSdk 37 | Covers ~97 % of devices, Glance needs ≥ 23 |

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
- Network use is limited to: update check (button), lesson downloads, the optional AI model download, and BYOK AI calls.
  None of them sends personal data.

### 3.5 Updates

- **Settings → Check for updates** (implemented): queries the latest public GitHub Release, compares it with the installed
  version and offers the APK download.
- The **Play Store build** (2027) gets its own product flavor that hides this button and uses Play's in-app update API instead.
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
- [x] CI/CD: PR checks; build on merge to `main`; public release only on version change
- [x] Gradle project skeleton: version catalog, `:app`, `:core:domain`, `:core:designsystem`, Compose
- [x] Signing config reading CI secrets; `versionName`/`versionCode` from `version.properties`
- [x] Android lint in PR checks (warnings are errors)
- [x] Design system v0: parchment/wood/gold pixel frames, pixel button, stat bar, title banner, pixel font, code-defined sprites
- [x] Domain rules v0 with tests: 100-scale normalization, age/sex norm groups, sub-stats, decay, XP curve, hidden willpower & task prescription, version comparison
- [x] Character sheet v0 (avatar + expandable sub-stats) and Settings with **Check for updates**
- [ ] ktlint/detekt
- [x] Room (KSP); manual DI instead of Hilt

### Phase 1: MVP "Character & Habits" ✅
- [x] Onboarding: name, birth year, sex (for norms), character creator (4 hair styles, hair/skin/outfit/trouser palettes)
- [x] Character sheet: avatar, level + XP bar, coins, stats with expandable sub-stats, decay warning card
- [x] Habits: create (stat/sub-stat + difficulty), check off / undo for today, streaks with coin multiplier, archive
- [x] Activity log: 27 built-in activities across all 20 sub-stats, amount entry with reward preview, undo for today
- [x] Training gains with daily diminishing returns per sub-stat
- [x] XP/level engine, level-up coin bonus (paid once per level), auditable coin ledger
- [x] Daily tick (WorkManager + on app open): decay with catch-up after days offline, streak breaking; idempotent
- [x] IRL reward shop: custom rewards, repeatable/one-time, claim with confirmation, history
- [x] JSON backup export/import (Storage Access Framework) + Android Auto Backup of the database
- [x] Tests: 60+ tests incl. Room repository tests and rendered screenshots of every screen
- [ ] Moved to phase 3, together with notifications: notification settings (per-category on/off, pause)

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
- [x] Cosmetic shop: 20 items (hats, face, neck, pets, plant, light, seat, shelf, rug), some level-gated; try-on previews; buying equips; one item per slot, tap to swap or take off
- [x] Book-nook room on the character sheet: 4 tiers that grow with level (attic → study → library → tower), equipped furniture and pet appear in it
- [x] Animations: idle avatar bob, pet bob, animated coin counter, level-up scroll with fanfare
- [x] Sound effects synthesized in code (coin, check, level-up), no audio files; toggle in Settings. Background music: not planned (would need audio assets)
- [x] 17 achievements/badges that pay coins once
- [x] Database v4 (inventory, achievements) with a tested migration; backup format v4

### Phase 5: AI coach ✅
- [x] Coach tab with the owl: rule-based advice (tier 0, offline): untested → assessment, fading stats, unfinished tests, weakest sub-stat, streak praise
- [x] Lesson library: 11 lessons in `content/lessons/` + `manifest.json`, served from this repository; downloaded when opened, removed after N days unread (3/7/14/30/never), "download all" (keeps forever), delete, storage used; pin to keep a lesson; cleanup runs with the daily tick
- [x] Lessons expanded (v1.3.0): 41 lessons, basics and a next step for each of the 20 sub-stats, with tips, safety notes, self-check questions and practice tasks. Ticks are saved and finish the lesson. The coach picks unfinished lessons by score. `tools/lessons/build_manifest.py` writes sizes, reading times and checksums; a saved lesson whose checksum changed is downloaded again. Lessons go live for all installed versions when they reach `main`, so they only use Markdown that v1.0 can show
- [x] Equipment room and training room (v1.3.0): the player ticks 18 kinds of equipment; workouts are built from about 120 exercises by equipment, measured level, hidden willpower and time (`core/domain/.../training/`), survive closing the app, and are logged as one activity that credits the skills trained. AI lessons for physical skills know the equipment too
- [x] Bring-your-own-key: Claude (official Anthropic Java SDK, `claude-opus-5-5` by default, server-side refusal fallbacks), OpenAI and Gemini (HTTPS); model is editable; keys encrypted with an Android Keystore AES-GCM key, excluded from backups; test-connection button
- [x] AI lessons pitched to the player's score and hidden willpower; only the skill, the score and the player's note are sent
- [ ] On-device model (tier 1): **not shipped.** A local LLM runtime adds 20–40 MB of native code per ABI plus a 0.5–1.5 GB model download, which conflicts with the "lightweight" goal. The `LlmClient` interface makes it a drop-in later (e.g. MediaPipe LLM Inference) if wanted
- [ ] Fine-tune/LoRA dataset (stretch, depends on tier 1)
- [x] Database v5 (lessons) with a tested migration; backup format v5 (AI and pinned lessons). v6 adds lesson progress

### Phase 6: Polish & release ✅
- [x] Accessibility: 48 dp minimum touch targets on buttons and choices, larger color swatches, stat rows read as one item ("STR, 101"), descriptions for character/owl/room images, stats always labelled so color is never the only cue, text in sp (follows the system font size)
- [x] Localization scaffold: per-app language config (Android 13+), locale filtering, guide in `docs/LOCALIZATION.md`
- [x] Performance: APK size budget (25 MB) checked in CI; release APK ~3.9 MB; R8 + resource shrinking; `profileinstaller` installs the baseline profiles Compose/AndroidX ship. Measuring cold start needs a real device
- [x] Play Store: `github` and `play` flavors; the Play build uses Play in-app updates; CI builds a signed AAB for every release; `docs/PLAY_STORE.md` (listing, data safety, rating) and `docs/PRIVACY.md`
- [x] Version 1.0.0

## 5b. What's left: owner actions

Everything left needs your accounts, keys or art:

1. **Release signing**: create the keystore and add the four `ANDROID_KEYSTORE_*` secrets (§6). Until then the release workflow builds and tests `main` but can't publish. Once they're set, re-run the latest "Release APK" workflow (or merge any change) to publish **v1.0.0**.
2. **Art (optional)**: more reference images (`docs/ART_PROMPTS.md`) can replace the remaining code-drawn cosmetics; `tools/art/` turns a reference sheet into game assets.
3. **Google Play (2027)**: follow `docs/PLAY_STORE.md`.
4. **Optional**: your own AI key in the app (Coach → AI settings) to try AI lessons; real-device check of widgets, notifications and cold start.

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

**Signing is required for releases.** Android only installs an update when it is signed with the same key as the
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

The same key becomes the **upload key** for Play App Signing in 2027.

**Branch protection (recommended):** protect `main`, require PRs and require `PR Checks` to pass.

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
| On-device LLM size vs "lightweight" | Model and lessons are on-demand downloads, never in the APK; the rule-based coach is always there |
| Degradation feels punishing | Grace period, decay floor, warnings before decay; notifications can be paused but decay cannot |
| "Fully offline" vs online features | Everything core works offline. Online use is opt-in and limited to the update check, lesson/model downloads and BYOK AI |
| Pixel art workload | Layered sprites + palette swaps, CC0 starter packs, ship small item catalog and grow it |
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

