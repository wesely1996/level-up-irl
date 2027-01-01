# The workout app

**Status: built for version 2.0.0** (2026-12-26). This document says what the workout part does and why. How it works step by
step is in [`FLOWS.md`](FLOWS.md#10-workouts).

The old training room is a complete workout app inside Level Up IRL: choose a type of training, where, which
muscles, how hard and how long, then get guided through it with timers, records, statistics and a calorie estimate.
It stays offline, free of accounts and part of the game.

Contents: [decisions](#1-decisions) · [before](#2-what-was-there-before) · [categories](#3-categories) ·
[intensity](#4-intensity) · [exercises](#5-exercise-library) · [calories](#6-calories) ·
[weight and height](#7-weight-and-height) · [screens](#8-screens) · [player](#9-workout-player) ·
[progress](#10-progress-programs-and-own-workouts) · [game](#11-how-it-fits-the-game) ·
[safety](#12-safety-and-age) · [data](#13-data) · [privacy and Play](#14-privacy-and-google-play) ·
[release](#15-release-200) · [still open](#16-still-open) · [risks](#17-risks) · [sources](#18-sources)

## 1. Decisions

Decided by the owner:

| Question | Decision |
|---|---|
| Exercise pictures | A **body map** that lights up the trained muscles, plus numbered steps. No picture per exercise for now. |
| Outdoor cardio | Timer, and distance by **GPS** when the player wants it. |
| Weight and height | **Asked** when a character is created, **can be skipped**. Without a weight there are no calories. |
| Delivery | **One release** with everything: 2.0.0. |

Chosen while building:

| Topic | Choice |
|---|---|
| Calories | "Active" calories: what the workout burned on top of sitting still. Always shown as an estimate ("~150"). |
| Calories and the game | Calories never pay XP or coins. No calorie goals, no weight-loss goals, no BMI. |
| Under 18 | Calories start switched off and can be switched on. No heavy low-rep sets and no one-rep-max estimates (§12). |
| Units | kg/cm/km or lb/ft/mi, preset from the phone's region, changeable in Settings. |
| Logging | Every set can be logged with weight and reps. A simple mode with one tick per exercise stays. |
| Food diary | None. It would need a food database, and the app stays light. |

## 2. What was there before

Version 1.4.0 had 119 exercises, 18 kinds of equipment, 7 workout types and a list with one tick per exercise. It had no muscle
groups, places, intensity, timers, weights, history, records, programs, own workouts or calories.

What stayed: the equipment room, the level per skill, hidden willpower, swapping an exercise, one reward per workout with undo,
and all saved exercise ids. An update moves the equipment list and a running workout to their new places.

## 3. Categories

The player picks a type in the training hall and answers a few questions on one page. Each answer narrows the next, impossible
choices don't appear, and the last choice is remembered. **"Pick for me"** and the training hall's own suggestion skip all of them.

```mermaid
flowchart LR
    A[Type] --> B[Place] --> C[Target or format] --> D[Intensity] --> E[Length] --> F[Preview: exercises, minutes, calories]
    P[Suggestion, program or own workout] --> F
    F --> G[Start]
```

| Type | Place | Target | Extra choice |
|---|---|---|---|
| **Strength** | Home · Gym | Full body, upper body, lower body, push, pull, core, or 1 to 3 single muscles | Goal: strength, muscle or endurance |
| **Calisthenics** | Home · Gym · Outdoors | Same as strength | Skills: first push-up, first pull-up, dip, handstand, single-leg squat, L-sit, muscle-up |
| **Cardio** | Outdoors · Home · Gym · Pool | Run, walk, ride · treadmill, bike, rower, elliptical, stairs · jump rope, step, shadow boxing · swim | Steady, intervals, hills; by time or by distance |
| **HIIT and circuits** | Home · Gym | Full body, upper body, lower body, core | 20/40, 30/30, 40/20, 20/10, every minute on the minute, as many rounds as possible |
| **Flexibility** | Anywhere | Full body, hips and legs, back, shoulders and neck, splits | Stretching, mobility, yoga flow, morning, before bed, foam rolling |
| **Balance and agility** | Home · Gym | Mixed, balance, footwork, jumps, reaction | none |
| **Sport** | Anywhere | 32 sports, such as football, basketball, tennis, climbing, martial arts, dancing, and "something else" | Logged only: minutes and effort |

**Single muscles (15):** chest, shoulders, biceps, triceps, forearms, abs, side abs, upper back, lats, lower back,
glutes, front thighs, back thighs, inner thighs, calves.

**Place and equipment:** the equipment room gets two lists, *Home* and *Gym*. The gym list starts with everything a
normal gym has, and the player unticks what is missing. Players who tapped "I go to a gym" before 2.0 get their list as
the gym list, everyone else as the home list. New equipment: elliptical, stair climber, cable machine, punching bag, foam roller.

**Length:** 10, 15, 20, 30, 45, 60, 75 or 90 minutes.

## 4. Intensity

The player picks how hard today should feel. The measured level decides *which* exercises are suitable, and hidden
willpower fine-tunes the amounts inside the chosen range.

| | Light | Moderate | Hard |
|---|---|---|---|
| Reps with weights, muscle goal | 12–15 | 8–12 | 6–8 |
| Reps with weights, strength goal | 8–10 | 5–8 | 3–5 |
| Reps with weights, endurance goal | 15–20 | 15–20 | 20–25 |
| Reps left in the tank | 4 or more | 2 to 3 | 1 to 2 |
| Cardio, talk test | Full sentences | Short sentences | Single words |
| HIIT, suggested | 20 s on, 40 s off | 30/30 | 40/20 |

Exercises for small muscles never go below 10 reps, and players under 18 never below 8. "How did it feel?" after a workout moves the
next suggestion: once too hard makes it easier, twice too easy makes it harder. After a hard workout, the suggestion spares the same
muscles for two days, after a normal one for a day.

## 5. Exercise library

**309 exercises** in `core/domain/.../training/catalog/`, one file per group. Ids that existed before 2.0 didn't change.

| Group | Exercises |
|---|---|
| Chest, shoulders, triceps | 53 |
| Back, biceps, forearms | 45 |
| Front and inner thighs, calves | 35 |
| Glutes, back thighs, lower back | 29 |
| Abs and side abs | 33 |
| Cardio | 29 |
| HIIT and agility | 29 |
| Balance | 10 |
| Stretching, mobility, yoga, foam rolling | 46 |

Each exercise has a name, level, equipment, dose, main and helping muscles, numbered steps, common mistakes, and where it makes sense an
easier variant. The variants form ladders such as wall push-up → incline → push-up → decline. Tests check that every exercise is
complete and that every possible choice gives a workout.

**Body map** ([`BodyMap.kt`](../core/designsystem/src/main/kotlin/com/levelupirl/designsystem/BodyMap.kt)): a grey figure from the front and the back
with the main muscles in gold and helping muscles in pale gold, the same colors as the muscle names next to it. It is on the exercise page, in the summary
and in the statistics (gold: at least half as many sets as the most trained muscle). For a new workout and for own exercises, muscles are chosen
by tapping the body or the names. A tap counts for the closest muscle within 10 dp. There is a male and a female figure, and the app shows the one that
fits the character. Where the sports top covers a muscle, the fabric takes its color. Two pictures with a color per muscle became each figure
and a map of its pixels, see [`tools/art/README.md`](../tools/art/README.md).

## 6. Calories

**Formula:** `active kcal = (MET × weight in kg − resting kcal per hour) × hours`

- A MET says how much energy an activity takes compared to sitting still, which is 1. The values come from the **2024 Adult
  Compendium of Physical Activities**, which is free for commercial use. It asks not to change or mix the values and to
  be cited, so each value is stored unchanged with its code, and Settings names the source.
- Resting energy uses the Harris–Benedict equation the Compendium prints, from weight, height, age and sex. Without a
  height it is 1 kcal per kg and hour.
- Height changes the result little: about 2 % in the average-sized examples below, 9 % in the heavier one.
- Padel and pickleball have no value in the Compendium, so the sports list has "something else" for them.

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

**Where it appears:** preview, player (counts up), summary, history, statistics, and for physical activities
added in the Log tab. The time that counts is the real training time without pauses.

**Limits, said in the app:** the values are averages for adults aged 19 to 59 and don't know fitness or technique.
Numbers are rounded to 5 kcal.

## 7. Weight and height

- **New players:** a part of the character page after date of birth and sex, marked optional, with a unit switch. Empty fields are fine.
- **Existing players:** one card in the training hall, *Add* or *Not now*. *Not now* never asks again.
- **Later:** a *Body* page in the training hall to change, add or **delete** both values.
- **History:** each new weight is saved with its day, and a small chart shows it. No target weight, no reminders, no
  judging text or colors.
- **Old workouts** keep their number, because the weight used is saved with each workout. Deleting weight and height removes it
  there too, only the calories stay.
- Accepted: 25 to 300 kg and 100 to 250 cm. Anything else asks to check the number.

## 8. Screens

The five tabs stayed. The Log and Coach tabs open the training hall.

| Screen | Contents |
|---|---|
| **Training hall** | Continue a running workout, the program's next workout, a suggestion, tiles for the types, sports, this week, programs, own workouts, exercises, history, statistics, equipment, body |
| **New workout** | The choices from §3 on one page, with a live line such as "6 exercises · 32 min · ~150 kcal" |
| **Preview** | The list with sets, reps and rest. Change, swap, remove, add, reorder, shuffle, save as own workout, start |
| **Player** | See §9 |
| **Summary** | Time, sets, total weight lifted, distance, calories, new records, body map, XP and coins, "How hard was it?" |
| **Exercise library** | Search and filters: kind, muscle, own equipment, level |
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
- **Rest timer** starts by itself: skip, add 15 s, ticks in the last three seconds, sound and vibration at the end, next exercise shown.
- **Timed exercises and intervals:** ten seconds to get ready, big countdown, round counter, a sound for every change.
- **Spoken cues** (optional) with the phone's own voice: "Run", "Walk", "10 seconds left".
- **Cardio:** stopwatch with a goal in minutes or distance. The distance comes from GPS or is typed in at the end.
- **GPS** for runs, walks and rides: distance, pace or speed, splits per kilometer or mile, and a pause by itself at traffic
  lights. The route is drawn as a line without a map, because maps need the internet.
- **Extras:** supersets, plate calculator for barbells, note per exercise, going back, swap or skip at any time.
- **Pause** by hand, and by itself after 20 minutes without a tap, so a forgotten workout doesn't earn hours.
- **Keeps running** when the phone is locked or another app is open, with the timer and buttons in a notification. The app being
  closed or the phone restarting doesn't lose the workout.
- **Simple mode:** the list with one tick per exercise, without timers.

*Technical:* times are calculated from saved start times, never counted in the background
([`Session.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Session.kt)). A foreground service of type
`health`, with GPS also `location`, keeps sounds on time while locked. The type needs `FOREGROUND_SERVICE_HEALTH` and one listed
sensor permission; `HIGH_SAMPLING_RATE_SENSORS` only has to be declared, so no permission question appears, and the app never reads a
sensor through it. If Google Play objects to that, the fallback is keeping the screen on during a workout.

## 10. Progress, programs and own workouts

**Next weight or reps.** First one more rep, and when every set reaches the top of the range, a bit more weight: 2.5 kg for
the upper body, 5 kg for the lower body, or the smallest step the player set. After two failed workouts or a break of four weeks it
suggests 10 % less. Bodyweight exercises add reps up to the top of their range. Machines that help, such as the assisted
dip, have no weight progress, because more weight makes them easier.

**Records:** heaviest weight, most reps, longest hold, fastest pace, longest distance, and an estimated one-rep max for
adults (`weight × (1 + reps ÷ 30)`, only from sets of up to 10 reps).

**Statistics** for 7 days, 30 days and a year: workouts, minutes, active calories, weight lifted, distance and sets per muscle, also on the body map. The
history has a calendar, and each exercise has its own progress chart.

**Own workouts:** build one from scratch, save any workout from the preview, or repeat an old one from the history. **Own exercises:** name, type,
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
programs. The exercises stay the same for four weeks, so progress shows. One program runs at a time, and its next workout is at the top of
the training hall.

## 11. How it fits the game

- **One reward per workout**, as today: about 1 XP and half a coin per minute, with undo and the daily limit per skill.
- **Intensity doesn't change XP or coins,** so nobody is pushed to train too hard. Calories, weights and records don't pay
  either: they are typed in by hand.
- **Skills** are credited by movement pattern as today. New exercises for single muscles count for their pattern (curls
  for pull, calf raises for legs).
- **Goals:** a new kind, "3 workouts" a week. Workouts of at least five minutes count, also ones logged by hand.
- **Badges, paid once:** first workout, 10, 50 and 100 workouts, all types tried, first program finished, first record.

## 12. Safety and age

- Before the first workout, three questions about heart problems, current injuries or pregnancy, and dizziness or chest
  pain during exercise. A yes shows the advice to ask a doctor first and starts with light. The answers aren't saved,
  only that the page was seen.
- "Stop when something hurts sharply" stays on every workout. Heavy barbell exercises mention safety bars or a spotter.
- **Under 18:** calories start switched off, sets have at least 8 reps, and there are no one-rep-max estimates. Only the
  birth year is saved, so in doubt the app assumes the younger age. The rep limit fits published advice for young people, which
  recommends 8 to 15 reps ([CSEP](https://sfu.ca/~ryand/kin343/CSEPKids.pdf), [NSCA](https://pubmed.ncbi.nlm.nih.gov/19620931/)). Leaving
  out the one-rep max is my own cautious choice.
- The app is not a medical device, and says so in Settings and in the store description.

## 13. Data

Exercises, programs and sports are Kotlin code, so the compiler and tests check them. Everything else is in database version 7, which has a tested
migration from version 6. The backup format is 7 too, and older backups still load.

| Table | Holds |
|---|---|
| `profile.heightCm`, `body_weight` | Height, and the weight per day |
| `equipment` | The home and gym lists |
| `workout`, `workout_set` | Finished workouts with everything they need to be shown again, and their sets |
| `routine`, `own_exercise`, `program` | Own workouts, own exercises, started programs |
| `route_point` | GPS positions |
| `session` | The running workout, not part of backup files |

- The equipment list moved from the settings into the database, so backups include it.
- Weights are saved in kg and distances in meters. Units only change what is shown.
- Undoing a workout's reward deletes the workout, and deleting a workout from today takes back its reward.

## 14. Privacy and Google Play

- Weight, height, workouts and routes are never sent to the AI provider, in a report or anywhere else by the app.
- They **are** part of the backup file and of Android's own backup to the player's Google account, like all game data. Routes are
  left out of backup files unless the player switches them on, because they show where the player lives. Android's own backup
  includes them. The app and [`PRIVACY.md`](PRIVACY.md) say so.
- Routes can be deleted one by one or all at once. The distance stays.
- Location is only asked for when the player switches GPS on, only "while using the app", and only used while that workout runs.
- What Google Play wants to know about all this is in [`PLAY_STORE.md`](PLAY_STORE.md).

## 15. Release 2.0.0

- [x] Weight and height: character page, card for existing players, body page, units
- [x] Types, places, targets, intensity, goal and length; new workout screen and preview
- [x] Exercise library with 309 exercises, muscles, steps and variants; library and exercise pages
- [x] Calories in workouts and for physical activities in the Log tab; sports with effort
- [x] Home and gym equipment lists
- [x] Player with sets, rest timer, intervals, warm-up and cool-down, pause, simple mode, notification, spoken cues
- [x] Weight suggestions, records, summary, plate calculator, supersets
- [x] Own workouts, own exercises, eight programs, history with calendar, statistics, workout goals and badges
- [x] GPS distance, pace, splits, pause at traffic lights, route line, deleting routes
- [x] Safety page and under-18 rules
- [x] Body map (2.1.0), with a female figure (2.2.0)

*Tests:* every possible choice gives a workout with different exercises, also without equipment, and doesn't last much longer than
chosen; every exercise is complete; timers with a clock the tests move, including a closed app and forgotten workouts; recorded sample
routes with gaps and bad signal; migration from version 6; restore of older backups; every screen as a picture; the whole way through the app.

**Ideas for later:** exercise pictures, Health Connect, heart rate sensors, watch app, counting reps with the phone's
sensors, a widget for the next workout.

## 16. Still open

1. **A try on a real phone:** timers and sounds while locked, reading the player from the floor, and a run with GPS. Tests on a computer
   can't check how exact the distance is.
2. **For Google Play in 2027:** the declarations and the short videos listed in [`PLAY_STORE.md`](PLAY_STORE.md).

## 17. Risks

| Risk | What helps |
|---|---|
| Exercise texts contain mistakes | One fixed structure and checks in tests. A trainer's look would still be worth it. |
| Too many choices on one screen | A ready suggestion, remembered choices, narrowing answers |
| Calories read as exact | "~", rounding, no goals, an explanation on the body page |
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
- Training under 18: [CSEP position paper](https://sfu.ca/~ryand/kin343/CSEPKids.pdf), [NSCA position statement 2009](https://pubmed.ncbi.nlm.nih.gov/19620931/)
