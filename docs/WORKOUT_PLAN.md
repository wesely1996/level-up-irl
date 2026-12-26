# Workout app plan

**Status: planned, nothing here is built yet.** Written for version 1.4.0, 2026-12-26.

The training room becomes a complete workout app inside Level Up IRL: choose a type of training, where, which
muscles, how hard and how long, then get guided through it with timers, records, statistics and a calorie estimate.
It stays offline, free of accounts and part of the game.

Contents: [decisions](#1-decisions) · [today](#2-what-exists-today) · [categories](#3-categories) ·
[intensity](#4-intensity) · [exercises](#5-exercise-library) · [calories](#6-calories) ·
[weight and height](#7-weight-and-height) · [screens](#8-screens) · [player](#9-workout-player) ·
[progress](#10-progress-programs-and-own-workouts) · [game](#11-how-it-fits-the-game) ·
[safety](#12-safety-and-age) · [data](#13-data) · [privacy and Play](#14-privacy-and-google-play) ·
[releases](#15-releases) · [owner](#16-needed-from-the-owner) · [risks](#17-risks) · [sources](#18-sources)

## 1. Decisions

Decided by the owner:

| Question | Decision |
|---|---|
| Exercise pictures | A **body map** that lights up the trained muscles, plus numbered steps. No picture per exercise for now. |
| Outdoor cardio | **Timer first**, the player types the distance. GPS is a separate last release. |
| Weight and height | **Asked** when a character is created, **can be skipped**. Without a weight there are no calories. |
| Delivery | **In steps**, each release usable by itself. |

Proposed in this plan, open to change:

| Topic | Proposal |
|---|---|
| Calories | "Active" calories: what the workout burned on top of sitting still. Always shown as an estimate ("about 150"). |
| Calories and the game | Calories never pay XP or coins. No calorie goals, no weight-loss goals, no BMI. |
| Under 18 | Calories start switched off and can be switched on. No heavy low-rep sets and no one-rep-max estimates (§12). |
| Units | kg/cm or lb/ft and km or miles, preset from the phone's region, changeable in Settings. |
| Logging | Every set can be logged with weight and reps. A simple mode with one tick per exercise stays. |
| Food diary | Not planned. It would need a food database, and the app stays light. |

## 2. What exists today

119 exercises in 9 movement patterns, 18 kinds of equipment, 7 workout types, lengths from 15 to 60 minutes. The
generator picks by equipment, measured level and hidden willpower. A workout is a list with one tick per exercise.

Missing: muscle groups, gym or home as a choice, intensity, timers, weights, history, records, programs, own workouts
and calories. Only 5 exercises use weight machines, and there are none for biceps, triceps or calves alone.

What stays: the equipment room, the level per skill, willpower, swapping an exercise, one reward per workout with undo,
and all saved exercise ids.

## 3. Categories

The player answers up to five questions on one screen. Each answer narrows the next, impossible choices don't appear,
and the last choice is remembered. **"Pick for me"** skips all of them.

```mermaid
flowchart LR
    A[Type] --> B[Place] --> C[Target or format] --> D[Intensity] --> E[Length] --> F[Preview: exercises, minutes, calories]
    P[Pick for me] --> F
    F --> G[Start]
```

| Type | Place | Target | Extra choice |
|---|---|---|---|
| **Strength** | Home · Gym | Full body, upper body, lower body, push, pull, core, or 1 to 3 single muscles | Goal: strength, muscle or endurance |
| **Calisthenics** | Floor only · Bars and rings | Same as strength | Skills: first push-up, first pull-up, dip, handstand, single-leg squat, L-sit, muscle-up |
| **Cardio** | Outdoors · Machine · At home · Pool | Run, walk, ride · treadmill, bike, rower, elliptical, stairs · jump rope, step, shadow boxing · swim | Steady, intervals, hills; by time or by distance |
| **HIIT and circuits** | Home · Gym | Full body, upper body, lower body, core | 20/10, 30/30, 40/20, every minute on the minute, as many rounds as possible |
| **Flexibility** | Anywhere | Full body, hips and legs, back, shoulders and neck, splits | Stretching, mobility, yoga flow; morning, after training, before bed |
| **Balance and agility** | Anywhere | Balance, footwork, jumps, reaction | none |
| **Sport** | Anywhere | About 20 sports, such as football, basketball, tennis, climbing, martial arts, dancing | Logged only: minutes and effort |

**Single muscles (15):** chest, shoulders, biceps, triceps, forearms, abs, side abs, upper back, lats, lower back,
glutes, front thighs, back thighs, inner thighs, calves.

**Place and equipment:** the equipment room gets two lists, *Home* and *Gym*. The gym list starts with everything a
normal gym has, and the player unticks what is missing. Players who tapped "I go to a gym" before keep their list as
the gym list. New equipment: elliptical, stair climber, cable machine, punching bag, foam roller.

**Length:** 10, 15, 20, 30, 45, 60, 75 or 90 minutes.

## 4. Intensity

The player picks how hard today should feel. The measured level still decides *which* exercises are suitable, and hidden
willpower still fine-tunes the amounts inside the chosen range.

| | Light | Moderate | Hard |
|---|---|---|---|
| Weights: sets × reps | 2 × 12–15 | 3 × 8–12 | 4 × 5–8 |
| Reps left in the tank | 4 or more | 2 to 3 | 1 to 2 |
| Rest between sets | 60 s | 90 s | 150 s |
| Bodyweight | An easier variant | At the player's level | A harder variant or a slower tempo |
| Cardio, talk test | Full sentences | Short sentences | Single words |
| HIIT | Low-impact, 20 s on / 40 s off | 30/30 | 40/20 or 20/10 |
| Stretching | 1 × 30 s | 2 × 30 s | 3 × 45 s, never into pain |

The strength goal shifts the reps: strength fewer, endurance more. After a hard day for a muscle, "Pick for me"
leaves that muscle alone for two days.

## 5. Exercise library

From 119 to **about 250** exercises. Existing ids never change.

| Group | Today | Target | Mainly new |
|---|---|---|---|
| Chest, shoulders, triceps | 18 | 52 | Incline and cable presses, flys, lateral raises, triceps work, handstand steps |
| Back, biceps, forearms | 15 | 38 | Curls, cable and machine rows, shrugs, pull-up steps, grip work |
| Front and inner thighs, calves | 15 | 32 | Leg extension, hack squat, lunges, calf raises, single-leg squat steps |
| Glutes, back thighs, lower back | 12 | 24 | Hip abduction, back extension, cable pull-through, Nordic curl steps |
| Abs and side abs | 16 | 26 | Cable work, leg raises, L-sit steps |
| Cardio | 10 | 20 | Elliptical, stairs, hills, tempo, swim sets |
| HIIT and agility | 13 | 18 | Low-impact versions, punching bag, ladder steps |
| Balance | 7 | 10 | Harder single-leg work |
| Stretching, mobility, yoga | 13 | 30 | Stretches for every muscle, yoga poses in flows, foam roller |
| **Total** | **119** | **250** | |

Each exercise gets, besides today's name, level, equipment and dose:

- types it belongs to, main muscles and helping muscles
- 3 to 5 numbered steps, 1 to 3 common mistakes and a breathing hint
- an easier and a harder variant, which form ladders such as wall push-up → incline → push-up → decline
- what is recorded: weight and reps, reps, time, or time and distance

**Body map:** a pixel-art figure from the front and the back. Main muscles glow gold, helping muscles pale gold, and the
names are always written next to it. The same figure shows the target choice and the week's trained muscles.

## 6. Calories

**Formula:** `active kcal = (MET × weight in kg − resting kcal per hour) × hours`

- A MET says how much energy an activity takes compared to sitting still, which is 1. The values come from the **2024 Adult
  Compendium of Physical Activities**, which is free for commercial use. It asks not to change or mix the values and to
  be cited, so each value is stored unchanged with its code, and Settings names the source.
- Resting energy uses the Harris–Benedict equation the Compendium prints, from weight, height, age and sex. Without a
  height it is 1 kcal per kg and hour.
- Height changes the result little: about 2 % in the average-sized examples below, 9 % in the heavier one.

| Training | Light | Moderate | Hard |
|---|---|---|---|
| Weights | 3.5 (02054) | 3.5 (02054) | 6.0 (02050) |
| Calisthenics | 2.8 (02024) | 3.8 (02022) | 6.5 (02057) |
| Circuit | 3.5 (02034) | 5.0 (02035) | 7.5 (02040) |
| HIIT | 3.5 (02034) | 7.0 (02210) | 11.0 (02214) |
| Stationary bike | 4.0 (01214) | 6.0 (01220) | 8.0 (01228) |
| Rowing machine | 5.0 (02071) | 5.0 (02071) | 7.3 (02070) |
| Elliptical | 5.0 (02048) | 5.0 (02048) | 9.0 (02049) |
| Jump rope | 8.3 (15552) | 11.8 (15551) | 12.3 (15550) |
| Swimming | 5.8 (18292) | 8.0 (18290) | 9.8 (18230) |
| Stretching | 2.3 (02101) | 2.3 (02101) | 2.3 (02101) |
| Yoga flow | 2.3 (02150) | 2.7 (02185) | 4.0 (02160) |

The Compendium has no separate value for light weight training, so light and moderate share one. Balance has no entry
of its own and uses mild stretching (2.3).

**Runs, walks and rides** use the speed, once the distance is entered. The nearest listed speed counts:

| Activity | Examples from the table |
|---|---|
| Walking | 4 km/h 3.0 (17170) · 5.6–6.3 km/h 4.8 (17200) · 6.4–7.1 km/h 5.5 (17220) |
| Running | 8.0–8.4 km/h 8.5 (12030) · 9.7–10.1 km/h 9.3 (12050) · 12.9 km/h 12.0 (12090) |
| Cycling | 16–19 km/h 6.8 (01020) · 19–22 km/h 8.0 (01030) · 23–26 km/h 10.0 (01040) |

Without a distance: running 7.5 (12020), walking 3.5 (17160), cycling 7.0 (01014).

**What it gives** (active kcal, calculated with the formula):

| | 80 kg, 180 cm, man, 35 | 60 kg, 165 cm, woman, 30 | 120 kg, 170 cm, man, 50 |
|---|---|---|---|
| Weights, moderate, 45 min | 153 | 114 | 245 |
| Weights, hard, 45 min | 303 | 226 | 470 |
| Run at 9.7 km/h, 30 min | 334 | 250 | 512 |
| HIIT, hard, 15 min | 201 | 150 | 307 |
| Brisk walk, 30 min | 154 | 115 | 242 |

**Where it appears:** preview, player (counts up), summary, history, weekly statistics, and for physical activities
added in the Log tab. The time that counts is the real training time without pauses.

**Limits, said in the app:** the values are averages for adults aged 19 to 59 and don't know fitness or technique.
Numbers are rounded to 5 kcal.

## 7. Weight and height

- **New players:** one page after date of birth and sex: "For the calorie counter. You can skip this." Two fields with a
  unit switch, and buttons *Continue* and *Skip*.
- **Existing players:** one card in the training hall, *Add* or *Not now*. *Not now* never asks again.
- **Later:** a *Body* page in Settings and in the training hall to change, add or **delete** both values.
- **History:** each new weight is saved with its day, and a small chart shows it. No target weight, no reminders, no
  judging text or colors.
- **Old workouts** keep their number, because the weight used is saved with each workout.
- Accepted: 25 to 300 kg and 100 to 250 cm. Anything else asks to check the number.

## 8. Screens

The five tabs stay. The Log and Coach tabs open the training hall.

| Screen | Contents |
|---|---|
| **Training hall** | Continue a running workout, today's suggestion, tiles for the types, programs, own workouts, history, library, equipment, body |
| **New workout** | The choices from §3 on one page, with a live line such as "6 exercises · 32 min · about 150 kcal" |
| **Preview** | The list with sets, reps and rest. Swap, remove, add, reorder, save as own workout, start |
| **Player** | See §9 |
| **Summary** | Time, sets, total weight lifted, distance, calories, new records, body map, XP and coins, "How hard was it?" |
| **Exercise library** | Search and filters: type, muscle, equipment, level |
| **Exercise page** | Body map, steps, mistakes, easier and harder variant, own records and history |
| **History** | Calendar and list; open, repeat or delete a workout |
| **Statistics** | See §10 |
| **Programs, own workouts, body** | See §10 and §7 |

## 9. Workout player

One big card at a time, made for a phone lying on the floor.

- **Order:** warm-up matching the trained muscles → exercises → cool-down with stretches for the same muscles. Both can
  be skipped.
- **Sets:** the last weight and reps are filled in; plus and minus buttons change them, one tap finishes a set. Warm-up
  sets don't count toward records.
- **Rest timer** starts by itself: skip, add 15 s, beep and vibration at the end, next exercise shown.
- **Timed exercises and intervals:** 3-2-1 start, big countdown, round counter, a sound for every change.
- **Spoken cues** (optional) with the phone's own voice: "Run", "Walk", "10 seconds left".
- **Cardio:** stopwatch or countdown, distance entered at the end, pace and speed calculated.
- **Extras:** supersets, plate calculator for barbells, note per exercise, swap or skip at any time.
- **Pause** by hand, and by itself after 20 minutes without a tap, so a forgotten workout doesn't earn hours.
- **Keeps running** when the phone is locked or another app is open, with the timer in a notification. The app being
  closed or the phone restarting doesn't lose the workout.
- **Simple mode:** the list with one tick per exercise, as today.

*Technical:* times are calculated from saved start times, never counted in the background. A foreground service of type
`health` keeps sounds on time while locked. By the Android docs it needs `FOREGROUND_SERVICE_HEALTH` and one listed
sensor permission; `HIGH_SAMPLING_RATE_SENSORS` only has to be declared, so no permission question appears. If Google
Play objects to that, the fallback is keeping the screen on during a workout.

## 10. Progress, programs and own workouts

**Next weight or reps.** When every set reaches the top of the range, the app suggests a bit more next time: 2.5 kg for
the upper body, 5 kg for the lower body, or the smallest step the player has. After two failed workouts it suggests 10 %
less. Bodyweight exercises first add reps, then move to the harder variant.

**Records:** heaviest weight, most reps, longest hold, fastest pace, longest distance, and an estimated one-rep max for
adults (`weight × (1 + reps ÷ 30)`, only from sets of up to 10 reps).

**Statistics** by week, month and year: workouts, minutes, active calories, weight lifted, distance, sets per muscle on
the body map, and a progress chart per exercise.

**Own workouts:** build from scratch, save a generated one, or repeat an old one. **Own exercises:** name, type,
muscles, equipment and what to record; they work everywhere, also in the generator.

**Programs:**

| Program | Length | Days per week | Place |
|---|---|---|---|
| First steps | 4 weeks | 2 | Home, no equipment |
| Dumbbells at home | 8 weeks | 3 | Home |
| Gym start, full body | 8 weeks | 3 | Gym |
| Upper and lower body | 8 weeks | 4 | Gym |
| Push, pull, legs | 8 weeks | 3 or 6 | Gym |
| Walk to 5 km | 9 weeks | 3 | Outdoors or treadmill |
| First pull-up | 8 weeks | 3 | Pull-up bar |
| More flexible | 4 weeks | 5 short ones | Home |

The player picks the weekdays. A missed day moves the plan and costs nothing. Every fourth week is lighter in the 8-week
programs. One program runs at a time, and its next workout is the training hall's suggestion.

## 11. How it fits the game

- **One reward per workout**, as today: about 1 XP and half a coin per minute, with undo and the daily limit per skill.
- **Intensity doesn't change XP or coins,** so nobody is pushed to train too hard. Calories, weights and records don't pay
  either: they are typed in by hand.
- **Skills** are credited by movement pattern as today. New exercises for single muscles count for their pattern (curls
  for pull, calf raises for legs).
- **Goals:** a new kind, "3 workouts this week". Existing goals keep counting workouts.
- **Badges, paid once:** first workout, 10, 50 and 100 workouts, all types tried, first program finished, first record.
- **Coach and widgets:** the coach's workout tip opens the new screen with the choices filled in. A widget for the next
  workout is an idea for later.

## 12. Safety and age

- Before the first workout, three questions about heart problems, current injuries or pregnancy, and dizziness or chest
  pain during exercise. A yes shows the advice to ask a doctor first and starts with light. The answers aren't saved,
  only that the page was seen.
- "Stop when something hurts sharply" stays on every workout. Heavy barbell exercises mention safety bars or a spotter.
- **Under 18:** calories start switched off, sets have at least 8 reps, and there are no one-rep-max estimates. Only the
  birth year is saved, so in doubt the app assumes the younger age. *This is my cautious choice; it gets checked against
  published youth training advice before release 1.*
- The app is not a medical device, and says so in Settings and in the store description.

## 13. Data

New exercises stay in Kotlin (`core/domain/.../training/`), split into one file per group, so the compiler and tests
check them. The text is small compared to the 25 MB app limit (now 4.2 MB).

| Release | Database | New |
|---|---|---|
| 1 | v7 | `profile.heightCm`; `body_weight` (day, kg); `workout` (day, start, end, type, place, target, intensity, minutes, calories, weight used, linked reward); `workout_exercise`; `equipment` (home and gym lists) |
| 2 | v8 | `workout_set` (exercise, set, reps, weight, seconds, distance, warm-up or not); running workout with its timers |
| 3 | v9 | `routine` and `routine_exercise`; `own_exercise`; `program_progress` |
| 4 | v10 | `route_point` |

- Every version gets a tested migration, and the backup format rises with it. Older backups still load.
- The equipment list moves from the settings into the database, so backups include it from now on.
- Weights are saved in kg and distances in meters. Units only change what is shown.
- A workout that is running during the update is kept.
- Undoing a workout's reward deletes the workout, and deleting a workout takes back its reward if it is from today.

## 14. Privacy and Google Play

- Weight, height and workouts are never sent to the AI provider, in a report or anywhere else by the app.
- They **are** part of the backup file and of Android's own backup to the player's Google account, like all game data.
  The onboarding text says so, and `PRIVACY.md` gets a section.
- **Data safety form:** data that is only processed on the phone and not sent off it doesn't need to be disclosed.
- **Health apps declaration** in the Play Console, and this sentence in the store description: "not a medical device and
  does not diagnose, treat, cure, or prevent any medical condition", plus the advice to ask a professional.
- **From release 2:** the foreground service must be declared with a description and a short video.
- **From release 4:** location permission "while using the app". A run starts with the app open, so background location
  shouldn't be needed. The policy text for it gets checked then.

## 15. Releases

Each release: tests, lint, screenshots, updated `FLOWS.md`, `PRIVACY.md` and `PLAY_STORE.md`, and a check that an update
from the previous version keeps all data.

### Release 1: categories, exercises, calories (1.5.0)
- [ ] Weight and height: onboarding, card for existing players, body page, units
- [ ] Types, places, targets, intensity, goal and length; new workout screen and preview
- [ ] Exercise library with 250 exercises, muscles, steps and variants; library and exercise pages
- [ ] Body map (written muscle names until the pictures arrive)
- [ ] Calories in workouts and for physical activities in the Log tab; sports with effort
- [ ] Home and gym equipment lists
- [ ] Workout history as a simple list
- [ ] Safety page and under-18 rules

*Tests:* every possible choice gives a workout with enough different exercises, also without equipment; the workout
never lasts longer than chosen; every exercise has muscles, steps and a type; every calorie value matches its code;
calorie examples from §6; migration from v6; restore of a format 6 backup.

### Release 2: workout player (1.6.0)
- [ ] Player with sets, rest timer, intervals, warm-up and cool-down, pause, simple mode
- [ ] Runs while locked, notification, spoken cues
- [ ] Weight suggestions, records, summary, plate calculator, supersets

*Tests:* timers with a fake clock, app closed and phone restarted in the middle, forgotten workout, suggestions, records.

### Release 3: programs and statistics (1.7.0)
- [ ] Own workouts and own exercises
- [ ] Eight programs
- [ ] Calendar, statistics, body map of the week, weight chart
- [ ] Workout goals and badges

*Tests:* missed days, pause and restart of a program, deleted own exercise in an old workout, undo with goals and badges.

### Release 4: GPS (1.8.0)
- [ ] Distance, pace, kilometer splits and auto-pause for runs, walks and rides
- [ ] The route as a simple line without a map, because maps need the internet
- [ ] Delete routes; choose whether backups include them

*Tests:* recorded sample routes with gaps and bad signal. Accuracy needs real runs with a phone.

**Ideas for later:** exercise pictures, Health Connect, heart rate sensors, watch app, counting reps with the phone's
sensors, a widget for the next workout.

## 16. Needed from the owner

1. **Go-ahead** for this plan, or changes to the proposals in §1.
2. **Two body map pictures** (front and back) from the prompts in [`ART_PROMPTS.md`](ART_PROMPTS.md#16-body-map-for-workouts).
   Release 1 can start without them.
3. **Trying each release on a real phone:** timers while locked, sounds, reading the player from the floor. GPS can't be
   checked any other way.
4. **For Google Play in 2027:** the health declaration and a short video of the workout timer.

## 17. Risks

| Risk | What helps |
|---|---|
| 250 exercise texts contain mistakes | One fixed structure, checks in tests, each group reviewed on its own. A trainer's look would still be worth it. |
| Too many choices on one screen | "Pick for me", remembered choices, narrowing answers |
| Calories read as exact | "About", rounding, no goals, an explanation one tap away |
| Harm for young players or people with eating problems | Skippable, can be switched off, no rewards or goals for calories or weight |
| The phone stops the timer to save battery | Times are calculated from the clock, so at worst a sound is late |
| The project becomes hard to change | All rules stay in `:core:domain` with tests, the screens only show them |

## 18. Sources

- [2024 Adult Compendium of Physical Activities](https://pacompendium.com/): MET values
  ([conditioning](https://pacompendium.com/conditioning-exercise/), [running](https://pacompendium.com/running/),
  [walking](https://pacompendium.com/walking/), [cycling](https://pacompendium.com/bicycling/),
  [water](https://pacompendium.com/water-activities/), [sports](https://pacompendium.com/sports/)) and the
  [resting energy equation](https://pacompendium.com/corrected-mets/). To cite: Herrmann SD et al., 2024, *J Sport
  Health Sci* 13(1):6–12.
- Android: [foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- Google Play: [health apps](https://support.google.com/googleplay/android-developer/answer/12261419),
  [foreground services](https://support.google.com/googleplay/android-developer/answer/13392821),
  [data safety](https://support.google.com/googleplay/android-developer/answer/10787469)

Not checked yet: which Compendium values are marked as estimates, how its weight training values count rests, and
published training advice for under 18s. This happens before release 1.
