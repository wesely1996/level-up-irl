# Art & screen reference prompts

> **Status:** these prompts were used for the art of versions 1.1.0 and 1.2.0. They are kept for new art in the same style and describe wishes, not
> the finished app: it has five tabs (Hero, Quests, Log, Shop, Coach), and the character is one recolorable sprite per hair style. How images become
> game art: [`tools/art/README.md`](../tools/art/README.md).

Use these to generate (or commission) reference images. Every prompt starts with the
shared **style block**, so all screens come out looking like one game. Paste the style block plus one
screen prompt into your image generator. Generate several, then pick the best one per screen.

---

## 0. Shared style block (prepend to every prompt)

> Cozy pixel-art mobile game UI, portrait phone screen 9:19.5. "Book nook" aesthetic mixed with a
> D&D-style RPG character sheet. Warm palette: dark walnut wood frames (#2E1B10, #5C3920, #8A5A33),
> aged parchment panels (#F3E3C3, #DDC49A), candle-gold accents and buttons (#E8A83A), ink-brown text
> (#3A2614), small leafy green plants (#5E8C3A). Clean, readable pixel font. Chunky 3-pixel panel borders
> with notched corners, soft inner shading, no gradients outside the pixel grid, no blur, no anti-aliasing.
> Stat colors: STR red #D9483B, DEX green #4FA845, INT blue #3D7DD8, WIS light blue #5AB0E6,
> CHA gold #E8B53A. Calm, warm, inviting; like a reading corner at night lit by a lamp.
> Original design, no existing game characters or logos.

---

## 1. Character sprite sheet (most important)

> Pixel-art character sprite sheet on a transparent or flat magenta (#FF00FF) background. One young adult
> adventurer, front-facing, standing idle, full body, **64×96 pixels per frame**, shown at 4× with a visible
> pixel grid. Chibi-leaning proportions (head about 1/3 of the height), soft 1-pixel dark-brown outline,
> 3-tone shading per material, light from the top-left. Messy brown hair, expressive dark eyes with a
> 1-pixel shine, small nose and mouth, visible ears. Open brown jacket with a hood collar over a light-grey
> t-shirt, blue jeans, brown boots. Row 1: the same body with 4 different hairstyles (short messy, long,
> spiky, bald). Row 2: 4 idle animation frames (subtle breathing / blink). Row 3: front, 3/4 and side views.

**What I need from it:** the final sprite will be split into layers (body, head, hair styles, outfits) so
the character creator can swap parts and recolor them. Ideally the art is drawn with flat colors per
material (skin, hair, jacket, shirt, trousers, boots), 3 shades each, so I can map each shade to a
recolorable key.

## 2. Book nook room (character sheet background)

> Pixel-art interior scene, 160×120 pixels shown at 4×. A small cozy reading nook in an attic: warm
> wooden floor planks, beige plaster wall with a wooden wainscot, a window with four panes and a potted
> plant on the sill (left), a tall bookshelf full of colorful book spines and a closed cabinet at the
> bottom (right), a worn leather armchair with a green cushion (far left), a round woven rug in the
> center where the character stands, a small hanging lantern. Evening light from the window, warm lamp
> glow. Leave the center of the rug empty for the character.

Variants (the room evolves with level): **Level 1** a tiny bare attic; **Level 10** more books, a desk with
a candle; **Level 25** a two-storey library tower with a spiral staircase.

## 3. Character Sheet screen (home)

> [style block] Mobile screen titled "CHARACTER SHEET – LEVEL 7" on a parchment scroll banner at the
> top. Below it a framed window into the book-nook room showing the pixel character standing on the rug.
> Beside or below: character name, level, a gold XP bar ("62% to level 8"), and a coin purse showing
> "1,240" with a gold coin icon. Then a parchment panel listing five stats as horizontal segmented bars
> with values: STR 112, DEX 96, INT 131, WIS 118, CHA 104, with a small note "Average adult =
> 100". One stat (INT) is expanded like an accordion, showing sub-stats: Science 128, History 119,
> Geography 110, Language 145, Math 152. A small warning card with a red exclamation icon: "Physical
> stats start fading tomorrow, train today!". Bottom: a wooden tab bar with 4 tabs: Hero, Habits, Log,
> Shop (with small pixel icons).

## 4. Daily Habits screen

> [style block] Screen titled "DAILY QUESTS & HABITS". Top card: small character portrait, "Character
> XP" bar, "Level 7". A "Weekly goal" and "Monthly goal" card, each with a short goal and a progress bar
> ("Read 4 books: 2/4", "50 push-ups in one set: 38/50"). Then a list of habits on parchment, each with
> a chunky pixel checkbox, name, a tiny stat icon and "+2 STR", a streak flame with a number, and a coin
> reward "+10". Some are checked with a green tick. A gold "+ New habit" button at the bottom.

## 5. Activity Log screen

> [style block] Screen titled "ACTIVITY LOG". A "Today" parchment panel with logged entries like
> "Strength workout · 45 min  +45 XP  +23 coins" with a small red undo cross. Below, a "Log an activity"
> panel with three category tabs (Physical / Mental / Creative & social) and a grid of activity tiles,
> each a 32×32 pixel icon plus label: dumbbell (Strength workout), running shoe (Running), open book
> (Reading), chess knight (Puzzles), laptop (Coding), paintbrush (Drawing), lute (Music), quill
> (Journaling), lotus (Meditation), speech bubble (Socializing).

**Also wanted:** a sheet of these activity icons alone, 32×32 each, same style, transparent background.

## 6. Log activity dialog

> [style block] A parchment dialog over a dimmed screen: title "RUNNING", a big number "30" with "−" and
> "+" pixel buttons and the unit "min", a reward preview row "+30 XP  +15 coins", a small hint in faded
> ink, and two buttons: gold "Log it" and parchment "Cancel".

## 7. Reward Shop screen

> [style block] Screen titled "REWARD SHOP" styled like a tiny fantasy merchant stall with a striped
> awning. A purse showing coins. Section "Real-life rewards": cards like "Chocolate bar – 80",
> "1 hour of gaming – 200", "New board game – 1,500 (one-time)" each with a small pixel icon and a "Buy"
> button. Section "Cosmetics": a grid of item cards for the avatar and room (wizard hat, green scarf,
> cat pet, potted fern, lantern, armchair), each with a price and some locked behind a level badge
> ("Lv 10").

## 8. Character creator (onboarding)

> [style block] Screen titled "A NEW ADVENTURE". The pixel character large in the center on the rug of
> the book nook, with left/right arrow buttons on each side to cycle options. Below: tabs for Hair /
> Face / Outfit / Colors; rows of selectable hairstyle thumbnails and color swatches (hair, skin tone,
> jacket, trousers). Text fields on parchment for name and birth year, a Male/Female toggle, and a large
> gold "Begin adventure" button.

## 9. Assessment test screen (Quick Start Check)

> [style block] Screen titled "TESTING: MENTAL & PHYSICAL AGILITY". A wooden sign with a pixel timer
> "00:45". A small gym corner scene with the character doing jumping jacks. Below, a parchment quiz card:
> "QUESTION 4/10 – Logic & Patterns" and a 3×3 grid of pixel symbols with one missing cell, and four
> answer buttons A–D showing symbols. A footer note with a yellow warning triangle: "Patience check: you
> can take a break between tests, but quitting mid-test counts against you."

## 10. Goal picker (weekly / monthly)

> [style block] A large unrolled scroll titled "PLAN YOUR WEEK". The owl wizard coach in the corner with
> a speech bubble: "Your STR is fading. Want a strength goal?". Three suggested goal cards with stat
> icons and short descriptions, one highlighted, plus a "Write my own" option and a gold "Seal the goal"
> button with a red wax seal.

## 11. AI coach (Book Nook Coach)

> [style block] Screen titled "BOOK NOOK AI COACH". A wise owl wearing a purple wizard hat and robe,
> reading a book at a desk in front of tall bookshelves (pixel art, 96×96 sprite). A speech bubble:
> "Ready to boost INT or STR? Let's set a weekly goal!". Below, parchment menu buttons with small icons:
> "Request stat retest", "Lesson: Functional strength basics", "Personalized goals", "AI settings & API
> key", and a gold "Generate lesson" button.

## 12. Lesson reader

> [style block] An open old book filling the screen, two parchment pages with a pixel title "Functional
> Strength Basics", short paragraphs, a small pixel illustration of a person doing a squat, a checklist
> of 3 steps with checkboxes, and a ribbon bookmark. Bottom bar: "Downloaded · removed after 7 days
> unread" with a pin icon to keep it.

## 13. Settings

> [style block] Screen titled "SETTINGS" like a wooden notice board with pinned parchment notes:
> "Notifications" (toggles: habit reminders, decay warnings, goal prompts; "Pause for 1 day / 1 week"),
> "Lessons storage" (Cleanup after: 3 / 7 / 14 / 30 days / Never; "Download all lessons (85 MB)"),
> "Backup" (Export / Restore), "App version 0.2.0" with a "Check for updates" button.

## 14. Home-screen widgets

> [style block] Four Android home-screen widgets on a wallpaper: (1) a 2×1 "Quick log" widget with a gold
> "+" and the 3 most used activity icons; (2) a 4×2 "Today's quests" checklist with pixel checkboxes;
> (3) a 2×2 character card with the avatar, level and XP bar, and the coin count; (4) a 4×1 strip of five
> tiny colored stat bars with one blinking red warning.

## 15. App icon

> Pixel-art app icon, 1024×1024 with a 108-dp adaptive-icon safe zone: an open book with a glowing gold
> star rising from its pages on a warm walnut-wood background, chunky pixels, readable at 48 px.

---

## 16. Body map for workouts

**Done:** male figure in version 2.1.0, female figure in 2.2.0 (`tools/art/body_map.py`).

Two pictures with the same figure, same size and same pose. Each muscle has its own flat color, so the app can light
it up alone. No style block needed, because the colors here are only a code.

**Front**

> Pixel-art anatomy chart of a neutral, faceless training mannequin, front view, standing straight, arms slightly away
> from the body, palms forward, feet hip-width apart, full body centered on a plain white background. Light-grey body,
> very short plain dark-grey shorts that leave the thighs visible. Sex-neutral, athletic but average build. Each muscle group is one flat, clearly separated color with a
> thin dark outline: chest red, shoulders blue, biceps green, forearms yellow, abs orange, side abs purple, front
> thighs cyan, inner thighs pink, calves brown. Left and right are mirrored. Chunky pixels, no gradients, no shading,
> no text, no labels.

**Back**

> The same mannequin in the same size and pose, seen from behind, on a plain white background. Same light-grey body and dark-grey
> shorts, with the glutes marked on the shorts. Flat, clearly separated colors with a thin dark outline: upper back red,
> shoulders blue, triceps green, forearms yellow, lats orange, lower back purple, glutes cyan, back thighs pink, calves
> brown. Left and right are mirrored. Chunky pixels, no gradients, no shading, no text, no labels.

**Female figure:** attach the two pictures above, so that pose, size and colors stay the same.

> Redraw the attached front-view mannequin as a female version. Keep the same pixel-art style, pose, image size, figure height, position and
> colors. Faceless, smooth head without hair, light-grey body, natural average athletic female build: narrower shoulders, slimmer waist, wider hips.
> Plain dark-grey sports top and very short plain dark-grey shorts that leave the belly and thighs visible. Neutral anatomy chart. Same muscle colors
> as in the front picture, plain white background, no gradients, no shading, no text, no labels.

> The same female mannequin in the same size, pose and position, seen from behind. Same sports top and shorts. Muscles covered by clothes are marked on
> top of the clothes. Same muscle colors as in the back picture, with the shoulder blades red like the upper back.

**Size:** 1024×1536 each. Slightly wrong colors are fine as long as neighboring muscles differ.

---

### How to send them back

- Send whatever comes out. I'll match **layout, mood and palette** from the screen images.
- For the **character, icons and room**, I'll need real pixel art at the stated sizes (with or without a
  4× upscale). AI-generated "pixel art" is usually off-grid, so I'll clean it up to an exact grid.
  Hand-made or Aseprite files are ideal.
