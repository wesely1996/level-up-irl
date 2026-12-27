# How the app works: state machines and flows

The rules of Level Up IRL as diagrams, drawn from the code of version 2.0.0. Each section names the
files it describes. **When you change a rule, change its diagram in the same pull request.**

The diagrams are [Mermaid](https://mermaid.js.org/) text, which GitHub draws by itself. In state diagrams,
a box is a state and an arrow is what moves the player or the item to the next one.

**The game**
[1. The game loop](#1-the-game-loop) ·
[2. Logging something](#2-logging-something) ·
[3. Undo](#3-undo) ·
[4. Stats that fade](#4-stats-that-fade) ·
[5. Habits and streaks](#5-habits-and-streaks) ·
[6. Goals and daily quests](#6-goals-and-daily-quests) ·
[7. The daily tick](#7-the-daily-tick) ·
[8. Tests](#8-tests) ·
[9. Hidden willpower](#9-hidden-willpower) ·
[10. Workouts](#10-workouts) ·
[10a. Things at home and ideas](#10a-things-at-home-and-ideas) ·
[11. Reward shop](#11-reward-shop) ·
[12. Cosmetics](#12-cosmetics)

**The coach**
[13. What the owl says](#13-what-the-owl-says) ·
[14. Lessons](#14-lessons) ·
[15. Lessons written by AI](#15-lessons-written-by-ai)

**The app**
[16. Opening the app](#16-opening-the-app) ·
[17. Screens](#17-screens) ·
[18. Reminders](#18-reminders) ·
[19. Backup and restore](#19-backup-and-restore) ·
[20. App updates](#20-app-updates) ·
[21. Modules and data](#21-modules-and-data) ·
[22. From a change to a release](#22-from-a-change-to-a-release)

---

## The game

### 1. The game loop

Tests set where the stats start, training moves them, and coins turn the effort into rewards.

```mermaid
flowchart TD
    TEST["Take a test"] -->|"sets the value"| STATS["Stats<br/>100 = average adult"]
    TRAIN["Train in real life and log it"] -->|"skill points"| STATS
    TRAIN -->|"XP"| LEVEL["Level"]
    TRAIN -->|"progress"| GOALS["Goals and daily quests"]
    REST["3 days without training"] -->|"−1 a day"| STATS
    STATS -->|"suggest"| GOALS
    TRAIN -->|"coins"| COINS["Coins"]
    GOALS -->|"coins"| COINS
    LEVEL -->|"bonus coins"| COINS
    COINS -->|"buy"| SHOP["Treats and cosmetics"]
    LEVEL -->|"unlocks items"| SHOP
```

### 2. Logging something

Activities, habits and workouts all end up in the same place: `grant()` in
[`GameRepository.kt`](../core/data/src/main/kotlin/com/levelupirl/data/repo/GameRepository.kt). It is one database
transaction, so either everything below happens or nothing does.

```mermaid
flowchart TD
    A["Activity<br/>Log tab or widget"] --> D
    H["Habit checked off<br/>Quests tab or widget"] --> D
    W["Workout finished<br/>Training hall"] --> D
    D["Add points to the skills,<br/>with diminishing returns"] --> C["Mark the category<br/>as trained today"]
    C --> AW["Add coins and XP, and save<br/>it all as one award"]
    AW --> L{"New highest<br/>level?"}
    L -->|"yes"| B["Pay 25 × level coins,<br/>once per level"]
    L -->|"no"| R
    B --> R["Pay or take back<br/>quest and goal rewards"]
    R --> SN["Save today's stats for<br/>the trend chart"]
    SN --> BA["Unlock new badges<br/>and pay their coins"]
    BA --> WI["Refresh the widgets"]
```

**Diminishing returns** ([`TrainingRules.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/progression/TrainingRules.kt)):
of the points a skill collects in one day, the first 1.0 counts in full, the next 2.0 count half, and the rest doesn't
count. A skill can therefore grow by at most 2.0 a day.

| Source | XP | Coins | Skill points before diminishing returns |
|---|---|---|---|
| Activity in minutes | 1 per minute | 0.5 per minute | 0.6 to 1.5 for 30 minutes, see [`ActivityCatalog.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/activity/ActivityCatalog.kt) |
| Activity in reps | 0.4 per rep | 0.2 per rep | About 0.8 for 20 push-ups |
| Habit | 10 | 5, 10 or 20 by difficulty, × streak bonus | 0.3 |
| Workout | Like the activity it is logged as | Same | By exercise, see [`Exercise.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Exercise.kt). Calories, weights and intensity change nothing |

Going from level *n* to *n* + 1 takes 50 × *n*^1.6 XP
([`XpCurve.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/progression/XpCurve.kt)).

### 3. Undo

Only things logged today can be undone: activities with ✕ in the log, habits by tapping them again.

```mermaid
flowchart TD
    U["Undo"] --> T{"Logged<br/>today?"}
    T -->|"no"| X["Nothing happens"]
    T -->|"yes"| R["Take back XP, coins<br/>and skill points"]
    R --> H{"A habit?"}
    H -->|"yes"| S["Restore the old streak"]
    H -->|"no"| L
    S --> L["Restore when the category<br/>was last trained"]
    L --> G["Take back quest and goal<br/>rewards that no longer fit"]
    G --> P["Save today's stats again"]
```

Level-up bonuses and badges are paid once and stay, so undoing and logging again never pays them twice.

### 4. Stats that fade

Stats fade by **category**: physical (STR, DEX), mental (INT, WIS) and creative & social (CHA). "Rest days" are the
days since anything in the category was last logged. Rules:
[`DecayEngine.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/stats/DecayEngine.kt).

```mermaid
stateDiagram-v2
    state "Fresh<br/>0 or 1 rest days" as Fresh
    state "Warning<br/>2 rest days" as Warning
    state "Fading<br/>−1 a day for each skill" as Fading
    state "Lowest point<br/>90 % of the last test result" as Floor

    [*] --> Fresh: character created
    Fresh --> Warning: second day without training
    Warning --> Fading: third day without training
    Fading --> Floor: nothing left to lose
    Warning --> Fresh: train
    Fading --> Fresh: train
    Floor --> Fresh: train
```

- Training stops the fading. Lost points come back through more training or a new test.
- An untested skill counts as tested at 100, so it never fades below 90.
- Taking a test sets the skill's value, but doesn't count as training.
- Pausing notifications doesn't pause the fading.

### 5. Habits and streaks

[`StreakRules.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/habits/StreakRules.kt),
`completeHabit()` and `uncompleteHabit()` in `GameRepository.kt`.

```mermaid
stateDiagram-v2
    state "Open, no streak" as New
    state "Done today" as Done
    state "Open, streak alive" as Alive

    [*] --> New: add a habit
    New --> Done: check off, streak is 1
    Done --> Alive: next day
    Alive --> Done: check off, streak +1
    Alive --> New: a day missed, streak is 0
```

- Tapping a habit again on the same day undoes the check and restores the state it had before.
- The coin bonus grows evenly with the streak, up to × 1.5 at 30 days.
- A long press removes a habit from any state. Everything it earned stays.

### 6. Goals and daily quests

One weekly goal (Monday to Sunday) and one monthly goal. Rules:
[`Goals.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/goals/Goals.kt), payments:
[`GoalEngine.kt`](../core/data/src/main/kotlin/com/levelupirl/data/repo/GoalEngine.kt).

```mermaid
stateDiagram-v2
    state "No goal yet" as Missing
    state "Running" as Active
    state "Reached, coins paid" as Reached
    state "Completed" as Completed
    state "Failed" as Failed

    [*] --> Missing: a new week or month begins
    Missing --> Active: pick a suggestion or write your own
    Active --> Reached: enough logged
    Reached --> Active: undo, coins taken back
    Reached --> Completed: the period is over
    Active --> Failed: the period is over
    Completed --> [*]
    Failed --> [*]
```

Each running goal gives one **quest** a day: what was left this morning, divided by the days left. After every change,
the app compares what was paid with what is earned:

```mermaid
flowchart TD
    A["Something was logged<br/>or undone, or a goal set"] --> Q{"Today's quest<br/>done?"}
    A --> G{"Whole goal<br/>reached?"}
    A --> W{"Full-size quest<br/>beaten by 20 %?"}
    Q -->|"now yes"| QP["Pay it"]
    Q -->|"no longer"| QB["Take the<br/>coins back"]
    G -->|"now yes"| GP["Pay it"]
    G -->|"no longer"| GB["Take the<br/>coins back"]
    W -->|"now yes"| WU["Willpower +1.5,<br/>once a day"]
    W -->|"no longer"| WD["Willpower −1.5"]
```

| | Full reward | Smallest reward |
|---|---|---|
| Daily quest | 15 coins | 1 coin |
| Weekly goal | 120 coins | 5 coins |
| Monthly goal | 500 coins | 5 coins |

A goal is **full-size** from about two average sessions a week. Smaller goals and their quests pay proportionally less.

### 7. The daily tick

`runDailyTick()` catches up on every day since it last ran, for example after the phone was off (at most
365 days). It works once a day; calling it again does nothing.

```mermaid
flowchart TD
    A["App opened, or a new day<br/>begins while it's open"] --> T
    B["Background worker,<br/>every 6 hours"] --> T
    C["Quick log or habit<br/>tapped on a widget"] --> T
    T{"Already ran<br/>today?"} -->|"yes"| Z["Nothing to do"]
    T -->|"no"| D["For every missed day:<br/>fade untrained categories"]
    D --> S["Set lost streaks to 0"]
    S --> G["Close goals whose<br/>week or month is over"]
    G --> P["Save today's stats for<br/>the trend chart"]
    P --> BA["Unlock new badges<br/>and pay their coins"]
```

The background worker ([`DailyTickWorker.kt`](../app/src/main/kotlin/com/levelupirl/app/work/DailyTickWorker.kt)) also
removes lessons nobody read for a while (see [14](#14-lessons)) and refreshes the widgets.

### 8. Tests

20 tests, one for each skill. Screen: [`TestScreen.kt`](../app/src/main/kotlin/com/levelupirl/app/ui/assessment/TestScreen.kt),
tests: [`TestBattery.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/assessment/TestBattery.kt).

```mermaid
stateDiagram-v2
    state "Available" as Available
    state "Instructions" as Intro
    state "Test running" as Running
    state "Quit this test?" as Ask
    state "Result saved, on cooldown" as Cooldown

    [*] --> Available
    Available --> Intro: start or retest
    Intro --> Available: not now
    Intro --> Running: I'm ready
    Running --> Ask: back or quit
    Ask --> Running: keep going
    Ask --> Available: quit, willpower −2
    Running --> Cooldown: finished, willpower +0.5
    Cooldown --> Available: after 7 or 3 days
```

- The result becomes both the skill's new value and the level it can't fade far below (see [4](#4-stats-that-fade)).
- Score = 100 + 15 × (result − average) ÷ standard deviation. Physical tests use averages by age and sex.
- Physical tests can be repeated after 7 days, all others after 3. An impossible number isn't saved.
- Breaks between tests are free. Turning the phone or switching apps doesn't count as quitting.

### 9. Hidden willpower

Never shown to the player. It starts at 100 and decides how hard the app pushes. Rules:
[`Willpower.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/willpower/Willpower.kt).

```mermaid
flowchart LR
    F["Finish a test"] -->|"+0.5"| W(("Willpower"))
    B["Beat a full-size daily quest<br/>by 20 %, once a day"] -->|"+1.5"| W
    Q["Quit in the middle<br/>of a test"] -->|"−2"| W
    W --> I["Effort: 80 % at 70 or less,<br/>about 87 % at 100,<br/>97 % at 145 or more"]
    I --> G["Size of suggested goals"]
    I --> R["Sets and reps in workouts"]
    I --> A["Easier or harder practice<br/>in AI lessons"]
```

### 10. Workouts

What the workout part offers and why is in [`WORKOUT_PLAN.md`](WORKOUT_PLAN.md). The rules are in
[`core/domain/.../training/`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/WorkoutBuilder.kt), the screens in
[`ui/training/`](../app/src/main/kotlin/com/levelupirl/app/ui/training/TrainingRoutes.kt).

**From an idea to a reward**

```mermaid
stateDiagram-v2
    state "Training hall" as Hall
    state "Choosing type, place,<br/>target, intensity, length" as New
    state "Preview" as Preview
    state "Safety questions" as Safety
    state "Workout running" as Running
    state "Summary" as Summary

    [*] --> Hall
    Hall --> New: pick a type
    Hall --> Preview: suggestion, program<br/>or own workout
    New --> Preview: show my workout
    Preview --> Safety: start, first time ever
    Safety --> Running
    Preview --> Running: start
    Running --> Summary: last step or finish
    Running --> Hall: delete it, or<br/>nothing was done
    Summary --> Hall: how did it feel?
    Hall --> Running: continue
```

The preview can be changed as much as the player likes: other sets, swapped, added or removed exercises, a new shuffle, or saved as an own
workout. One workout can run at a time, and starting another one asks first.

**How a strength workout is built** ([`WorkoutBuilder.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/WorkoutBuilder.kt))

```mermaid
flowchart TD
    A["Choices, equipment of the place,<br/>level, last 180 days"] --> B["Keep exercises this equipment<br/>and level allow"]
    B --> C["One exercise for each muscle<br/>of the target, with variety"]
    C --> D["Sets, reps and rest by goal,<br/>intensity and hidden willpower"]
    D --> W["Weight or reps from<br/>the last time"]
    W --> U["Warm-up and cool-down<br/>for the same muscles"]
    U --> E{"Fits the time?"}
    E -->|"too long"| F["Fewer exercises, but<br/>at least three,<br/>then fewer sets"]
    E -->|"time left"| G["More exercises,<br/>then more sets"]
    E -->|"yes"| H["Workout ready"]
    F --> H
    G --> H
```

The measured level comes from the skill's score: below 95 is level 1, below 115 level 2, above that 3. Skills without a test start at
level 1. Cardio, HIIT, flexibility and balance are built in the same way from their own choices.

**The running workout** ([`Session.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Session.kt), [`WorkoutPlayer.kt`](../app/src/main/kotlin/com/levelupirl/app/training/WorkoutPlayer.kt))

```mermaid
stateDiagram-v2
    state "Warm-up" as Warm
    state "Set, no time limit" as Set
    state "Hold or interval,<br/>with a countdown" as Timed
    state "Run, walk, ride,<br/>with a stopwatch" as Cardio
    state "Rest" as Rest
    state "Cool-down" as Cool
    state "Paused" as Paused

    [*] --> Warm
    Warm --> Set
    Warm --> Timed
    Warm --> Cardio
    Set --> Rest: set done
    Timed --> Rest: time is up
    Rest --> Set: time is up or skipped
    Rest --> Timed: time is up or skipped
    Set --> Cool: last set
    Timed --> Cool: last one
    Cardio --> Cool: finished
    Cool --> [*]
    Set --> Paused: pause, or 20 minutes<br/>without a tap
    Cardio --> Paused: pause, or standing<br/>still with GPS
    Paused --> Set: go on
    Paused --> Cardio: go on, or moving again
```

Every step can be paused; the diagram shows only the cases with an extra rule. Nothing counts seconds: every time on the screen is
calculated from saved start times. The workout is saved after each change, so it survives a closed app and a restarted phone, and catches up
afterwards. A service with a notification keeps the timers and sounds on time while the phone is locked.

**What happens at the end**, in one transaction ([`WorkoutRepository.kt`](../core/data/src/main/kotlin/com/levelupirl/data/repo/WorkoutRepository.kt)):

```mermaid
flowchart TD
    A["Workout over"] --> B{"Anything<br/>trained?"}
    B -->|"no"| X["Forget it"]
    B -->|"yes"| C["Save workout, sets, route<br/>and calories"]
    C --> D["Count records"]
    D --> P{"Next workout of<br/>the program?"}
    P -->|"yes"| P1["Program moves on"]
    P -->|"no"| G
    P1 --> G["One award: XP, coins,<br/>skills, goals, badges"]
```

**What to lift next time** ([`Progression.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Progression.kt))

```mermaid
flowchart TD
    A["Sets of the last workout<br/>with this exercise"] --> P{"More than 28<br/>days ago?"}
    P -->|"yes"| L["10 % lighter"]
    P -->|"no"| T{"Top of the range<br/>in every set?"}
    T -->|"yes"| M["One step heavier,<br/>back to the low end"]
    T -->|"no"| R{"Low end<br/>in every set?"}
    R -->|"yes"| O["Same weight,<br/>one more rep"]
    R -->|"no"| F{"Missed it<br/>twice in a row?"}
    F -->|"yes"| L
    F -->|"no"| S["Same again"]
```

**GPS** ([`Route.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Route.kt)): positions less exact than 35 m, moves smaller than 6 m and jumps faster than the sport allows don't count.
Standing for 15 seconds pauses a steady run. After two minutes without a signal, the way in between is left out.

**Programs** ([`Programs.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/training/Programs.kt)): one runs at a time. A missed day moves the next workout to the next chosen weekday and
costs nothing. The exercises change every four weeks.

### 10a. Things at home and ideas

[`HomeThings.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/home/HomeThings.kt),
[`Idea.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/home/Idea.kt),
[`IdeaCatalog.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/home/IdeaCatalog.kt),
[`HomeThingsScreens.kt`](../app/src/main/kotlin/com/levelupirl/app/ui/HomeThingsScreens.kt)

```mermaid
flowchart TD
    A["Player ticks things at home<br/>or adds their own"] --> B{"Which section?"}
    B -->|"Workouts"| W["Equipment list for<br/>workouts at home"]
    B -->|"all others"| T["Things at home"]
    ALWAYS["Always there: a pen,<br/>a notebook, the phone"] --> P
    T --> P{"Everything there<br/>an idea needs?"}
    P -->|"yes"| I["Possible: five mixed ideas<br/>a day, or all of a section"]
    P -->|"one thing missing"| M["With one more thing"]
    P -->|"more missing"| N["Not shown"]
    I --> D["I did it"]
    D --> L["Logged as an activity,<br/>like in the Log tab"]
    W --> AI["Lessons written by AI<br/>for this skill"]
    T --> AI
```

- Five ideas come from different sections, and those that use the player's things come first. They stay the same all day, until the player taps "Other ideas".
- The app knows only the name and section of the player's own things. They get one general idea each, except in the workout section, where they are used only for lessons.

### 11. Reward shop

Real-life treats with a price the player sets. Screen:
[`RewardsScreen.kt`](../app/src/main/kotlin/com/levelupirl/app/ui/RewardsScreen.kt).

```mermaid
stateDiagram-v2
    state "Too expensive" as Poor
    state "Can be claimed" as Ready
    state "Gone from the shop" as Gone

    [*] --> Poor: add a reward
    Poor --> Ready: enough coins
    Ready --> Poor: coins spent
    Ready --> Gone: claim a one-time reward
    Gone --> [*]
```

- A claim takes the coins and is added to "Recently claimed". Claims can't be undone.
- Repeatable rewards stay in the shop after a claim.
- A long press removes a reward from any state.

### 12. Cosmetics

Shop: [`CosmeticsShop.kt`](../app/src/main/kotlin/com/levelupirl/app/ui/CosmeticsShop.kt), items:
[`Cosmetics.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/cosmetics/Cosmetics.kt).

```mermaid
stateDiagram-v2
    state "Locked" as Locked
    state "For sale" as Sale
    state "Equipped" as Equipped
    state "Owned, put away" as Owned

    [*] --> Locked
    Locked --> Sale: level reached
    Sale --> Equipped: buy with coins
    Equipped --> Owned: tap, or equip another item of the same slot
    Owned --> Equipped: tap
```

---

## The coach

### 13. What the owl says

Works without internet and without AI. The first "yes" from the top decides. Rules:
[`Coach.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/coach/Coach.kt).

```mermaid
flowchart TD
    A{"No test<br/>taken yet?"} -->|"yes"| A1["Take the Quick Start Check"]
    A -->|"no"| B{"A category<br/>is fading?"}
    B -->|"yes"| B1["Train today to stop it"]
    B -->|"no"| C{"A category starts<br/>fading tomorrow?"}
    C -->|"yes"| C1["A short session keeps it"]
    C -->|"no"| D{"Tests left?"}
    D -->|"yes"| D1["Finish the other tests"]
    D -->|"no"| E{"Weakest skill<br/>below 100?"}
    E -->|"yes"| E1["A lesson for that skill"]
    E -->|"no"| F{"Best streak of<br/>7 days or more?"}
    F -->|"yes"| F1["Praise, try a harder goal"]
    F -->|"no"| G1["Pick any lesson"]
```

**Picked for you** ([`LessonPicks.kt`](../core/domain/src/main/kotlin/com/levelupirl/domain/coach/LessonPicks.kt))
shows four unfinished lessons, one per skill: first the skill the owl talks about, then from the weakest up. From a score of 110,
the "Next step" lesson comes before the basics.

### 14. Lessons

Library lessons are downloaded when they are opened. Code:
[`LessonLibrary.kt`](../core/data/src/main/kotlin/com/levelupirl/data/coach/LessonLibrary.kt).

```mermaid
stateDiagram-v2
    state "In the library" as Library
    state "Saved on the phone" as Saved
    state "Kept" as Kept
    state "Written by AI" as Ai

    [*] --> Library
    [*] --> Ai: ask the coach
    Library --> Saved: open it
    Saved --> Library: not read for 7 days
    Saved --> Kept: keep this lesson
    Kept --> Saved: stop keeping
    Ai --> [*]: the player deletes it
```

- The number of days can be 3, 7, 14, 30 or never. "Download all lessons" also sets it to never, and
  "Delete downloaded lessons" removes everything that isn't kept or written by AI.
- The list of lessons is downloaded at most once a day. Offline, the last list and all saved lessons still work.
- When a saved lesson was improved in the library, opening it downloads the new text. Offline, the saved text opens.

Practice tasks are remembered separately, so ticks survive the cleanup:

```mermaid
stateDiagram-v2
    state "Not finished" as Open
    state "Finished" as Finished

    [*] --> Open
    Open --> Finished: all practice tasks ticked
    Finished --> Open: a task unticked
```

### 15. Lessons written by AI

Optional, with the player's own API key. Code: [`CoachScreen.kt`](../app/src/main/kotlin/com/levelupirl/app/ui/CoachScreen.kt),
`LessonPrompts` in `Coach.kt`, [`AiProviders.kt`](../core/data/src/main/kotlin/com/levelupirl/data/coach/AiProviders.kt).

```mermaid
sequenceDiagram
    actor P as Player
    participant C as Coach tab
    participant K as Key store on the phone
    participant A as AI provider
    participant L as Saved lessons

    P->>C: Ask the coach for a lesson
    alt no provider chosen or no key saved
        C-->>P: Offer to open AI settings
    else ready
        P->>C: Pick a skill, add a note
        C->>K: Decrypt the API key
        C->>A: Skill, score, note, easy or challenging practice,<br/>and equipment or things at home for this skill
        alt the answer arrives
            A-->>C: Lesson text
            C->>L: Save it for good
            C-->>P: Open the lesson
        else wrong key, limit reached, refused or offline
            A-->>C: Error
            C-->>P: Explain what to do
        end
    end
```

Name, birth year, sex and everything else stay on the phone. See the [privacy policy](PRIVACY.md).

A bad lesson can be reported without leaving the app, with the warning triangle in its corner. It is there only when the report form is set up
([`LessonReporter.kt`](../core/data/src/main/kotlin/com/levelupirl/data/coach/LessonReporter.kt)):

```mermaid
stateDiagram-v2
    state "Reading the lesson" as Reading
    state "Report form" as Form
    state "Sending" as Sending
    state "Report sent" as Sent

    [*] --> Reading
    Reading --> Form: report this lesson
    Form --> Reading: cancel
    Form --> Sending: reason picked, send
    Sending --> Form: not delivered, try again
    Sending --> Sent: delivered
    Sent --> Reading: keep the lesson
    Sent --> [*]: delete the lesson
```

---

## The app

### 16. Opening the app

[`MainActivity.kt`](../app/src/main/kotlin/com/levelupirl/app/MainActivity.kt)

```mermaid
stateDiagram-v2
    state "Loading" as Loading
    state "Create a character" as Onboarding
    state "Plan your week" as Week
    state "Plan your month" as Month
    state "Main screen" as Main

    [*] --> Loading
    Loading --> Onboarding: no character yet
    Loading --> Week: no goal this week
    Loading --> Month: no goal this month
    Loading --> Main: both goals set
    Onboarding --> Week: begin adventure
    Onboarding --> Main: restore a backup
    Week --> Month: goal picked, none for the month
    Week --> Main: goal picked
    Month --> Main: goal picked
    Main --> Week: a new week begins
    Main --> Month: a new month begins
```

- New players must be 13 or over (`PlayerAge`). They enter their full date of birth, but only the year is saved.
- After restoring a backup, the goal screens appear only if the backup has no goal for the current week or month.
- The goal screens can't be skipped. They replace only the main screen, so they never interrupt a test, a lesson or a workout.
- The main screen asks for the notification permission once (Android 13 and newer).
- When a new level is seen for the first time, the main screen celebrates it.

### 17. Screens

```mermaid
flowchart LR
    M["Main screen"] --> HERO["Hero"]
    M --> QUESTS["Quests"]
    M --> LOG["Log"]
    M --> SHOP["Shop"]
    M --> COACH["Coach"]

    HERO --> AVATAR["Edit character"]
    HERO --> SETTINGS["Settings"]
    HERO --> TESTS["Test list"]
    COACH --> TESTS
    TESTS --> TEST["One test"]
    TEST -->|"next test"| TEST

    LOG --> TRAINING["Training hall"]
    COACH --> TRAINING
    TRAINING --> NEWW["New workout"]
    NEWW --> PREVIEW["Preview"]
    TRAINING --> PREVIEW
    PREVIEW --> PLAYER["Player"]
    PLAYER --> SUMMARY["Summary"]
    TRAINING --> PROGRAMS["Programs"]
    TRAINING --> OWN["My workouts"]
    OWN --> PREVIEW
    TRAINING --> EXERCISES["Exercises"]
    TRAINING --> HISTORY["History"]
    TRAINING --> STATISTICS["Statistics"]
    TRAINING --> EQUIPMENT["Equipment room"]
    TRAINING --> BODY["Body"]
    HISTORY --> SUMMARY

    LOG --> THINGS["Home equipment"]
    THINGS --> EQUIPMENT
    THINGS --> SECTION["One section"]
    THINGS --> IDEAS["Ideas"]
    SECTION --> IDEAS
    IDEAS --> IDEA["One idea"]

    COACH --> LESSON["Lesson"]
    COACH --> AI["AI settings"]
```

### 18. Reminders

[`ReminderWorker.kt`](../app/src/main/kotlin/com/levelupirl/app/notify/ReminderWorker.kt) runs about once an hour. Everything
happens on the phone; no server is involved.

```mermaid
flowchart TD
    A["Every hour"] --> B{"Notifications on,<br/>allowed and not paused?"}
    B -->|"no"| Z["Stay silent"]
    B -->|"yes"| G{"From 9:00: no goal for<br/>this week or month?"}
    B -->|"yes"| D{"From 9:00: stats fading<br/>today or tomorrow?"}
    B -->|"yes"| H{"From the chosen hour:<br/>habits still open?"}
    G -->|"yes"| G1["Plan your week<br/>or month"]
    D -->|"yes"| D1["Your stats<br/>need you"]
    H -->|"yes"| H1["Habits left<br/>today"]
```

Each kind is sent at most once a day and can be turned off separately. The habit reminder comes from 19:00 unless changed. A pause lasts
for today or for a week.

### 19. Backup and restore

[`BackupManager.kt`](../core/data/src/main/kotlin/com/levelupirl/data/backup/BackupManager.kt)

```mermaid
flowchart TD
    A["Export backup"] --> F["One JSON file, saved<br/>where the player wants"]
    F --> R["Restore in the settings"]
    F --> N["Restore on the first screen"]
    R --> C{"Replace all<br/>progress?"}
    N --> V
    C -->|"cancel"| X["Nothing changes"]
    C -->|"restore"| V{"A backup of this app,<br/>not from a newer version,<br/>with a character?"}
    V -->|"no"| E["Error, nothing changes"]
    V -->|"yes"| D["Replace the progress<br/>in one transaction"]
```

Exporting is in the settings. A new phone offers the restore on the first screen, instead of creating a character. After restoring, the
daily tick catches up with the days since the backup, and levels reached before the backup aren't celebrated again.

| Data | Backup file | Android's own backup |
|---|---|---|
| Character, stats, habits, goals, coins, rewards, cosmetics, badges, test results | Yes | Yes |
| Lessons written by AI, kept lessons, ticked practice tasks | Yes | Yes |
| Other downloaded lessons | No, they can be downloaded again | Yes |
| Weight, height, workouts, programs, own workouts and exercises, equipment, things at home | Yes | Yes |
| GPS routes | Only if switched on in the settings | Yes |
| Running workout | No | Yes |
| Settings | No | No |
| API keys | Never | Never |

### 20. App updates

The GitHub build checks only when the player taps the button
([`GitHubUpdateChecker.kt`](../app/src/github/kotlin/com/levelupirl/app/update/GitHubUpdateChecker.kt)). The Google Play
build asks Google Play instead.

```mermaid
stateDiagram-v2
    state "Not checked" as Idle
    state "Checking" as Checking
    state "Up to date" as UpToDate
    state "Update available" as Available
    state "Check failed" as Failed
    state "APK opens in the browser" as Download

    [*] --> Idle
    Idle --> Checking: check for updates
    Checking --> UpToDate: nothing newer
    Checking --> Available: newer release
    Checking --> Failed: offline
    UpToDate --> Checking: again
    Failed --> Checking: again
    Available --> Download: download
    Download --> [*]: the player installs it
```

The Google Play build ([`UpdatePanel.kt`](../app/src/play/kotlin/com/levelupirl/app/update/UpdatePanel.kt)) doesn't leave the app:

```mermaid
stateDiagram-v2
    state "Not checked" as Idle
    state "Google Play asks the player" as Ask
    state "Downloading" as Loading
    state "Ready to install" as Ready

    [*] --> Idle
    Idle --> Ask: newer version
    Ask --> Idle: no thanks
    Ask --> Loading: update
    Loading --> Idle: failed
    Loading --> Ready: downloaded
    Ready --> [*]: install and restart
```

### 21. Modules and data

Arrows point from the part that asks to the part that answers. `AppContainer` in
[`LevelUpApp.kt`](../app/src/main/kotlin/com/levelupirl/app/LevelUpApp.kt) creates each part once.

```mermaid
flowchart LR
    subgraph APP[":app"]
        UI["Screens"]
        WID["Widgets"]
        WORK["Background<br/>workers"]
        PLAY["Workout player<br/>and its service"]
    end
    subgraph DATA[":core:data"]
        REPO["GameRepository<br/>and GoalEngine"]
        WREPO
        HREPO
        BAK["BackupManager"]
        LES["LessonLibrary"]
        SET["SettingsStore"]
        KEY["ApiKeyStore"]
        AIC["AI clients"]
    end
    UI --> DATA
    WID --> DATA
    WORK --> DATA
    PLAY --> DATA
    WREPO["WorkoutRepository"] --> REPO
    REPO --> DB[("Room<br/>database")]
    WREPO --> DB
    HREPO["HomeRepository"] --> DB
    BAK --> DB
    LES --> DB
    LES -->|"download"| GH["Lessons<br/>on GitHub"]
    AIC -->|"player's key"| PROV["AI provider"]
```

`:core:domain` holds the game rules as plain Kotlin and `:core:designsystem` the pixel art, colors and font. Both know
nothing about the parts above, which use them.

Screens never write to the database themselves. They call one function of `GameRepository`, `WorkoutRepository` or `HomeRepository`, the database changes, and every
screen that shows the changed data updates by itself.

### 22. From a change to a release

[`pr-checks.yml`](../.github/workflows/pr-checks.yml) and
[`release-apk.yml`](../.github/workflows/release-apk.yml)

```mermaid
flowchart TD
    A["Pull request to main"] --> B["Tests and lint"]
    B --> C{"Green?"}
    C -->|"no"| A
    C -->|"yes"| M["Merge to main"]
    M --> LIVE["Changed lessons reach all<br/>installed versions within<br/>about a day"]
    M --> T["Tests again, then build<br/>APK and Play bundle"]
    T --> S{"APK under<br/>25 MB?"}
    S -->|"no"| X["Stop with an error"]
    S -->|"yes"| V{"Version already<br/>released?"}
    V -->|"yes"| N["Nothing is published"]
    V -->|"no"| K{"Signing key<br/>available?"}
    K -->|"no"| X
    K -->|"yes"| R["Public GitHub release<br/>with the signed APK"]
```

For a new release, the workflow also keeps the signed Play bundle as a download for 30 days.
