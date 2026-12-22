package com.levelupirl.domain.training

import com.levelupirl.domain.stats.SubStat
import com.levelupirl.domain.training.Equipment.*
import com.levelupirl.domain.training.Pattern.*

/**
 * What an exercise trains. [subStat] decides the difficulty level; [gainPerMinute] matches the
 * calibration of ActivityCatalog.
 */
enum class Pattern(val subStat: SubStat, val restSeconds: Int, val gainPerMinute: Map<SubStat, Double>) {
    PUSH(SubStat.UPPER_BODY, 60, mapOf(SubStat.UPPER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    PULL(SubStat.UPPER_BODY, 60, mapOf(SubStat.UPPER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    SQUAT(SubStat.LOWER_BODY, 60, mapOf(SubStat.LOWER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    HINGE(SubStat.LOWER_BODY, 60, mapOf(SubStat.LOWER_BODY to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    CORE(SubStat.CORE, 45, mapOf(SubStat.CORE to 0.08, SubStat.MUSCULAR_ENDURANCE to 0.02)),
    CARDIO(SubStat.CARDIO, 0, mapOf(SubStat.CARDIO to 0.05, SubStat.LOWER_BODY to 0.01)),
    AGILITY(SubStat.AGILITY, 40, mapOf(SubStat.AGILITY to 0.04, SubStat.CARDIO to 0.02)),
    BALANCE(SubStat.BALANCE, 15, mapOf(SubStat.BALANCE to 0.05, SubStat.CORE to 0.01)),
    MOBILITY(SubStat.BALANCE, 10, mapOf(SubStat.BALANCE to 0.05, SubStat.CORE to 0.01)),
}

enum class DoseUnit { REPS, SECONDS, MINUTES }

/** How much of an exercise one set is, from an easy to a demanding amount. */
data class Dose(val unit: DoseUnit, val low: Int, val high: Int, val perSide: Boolean = false)

data class Exercise(
    val id: String,
    val name: String,
    val pattern: Pattern,
    /** 1 = beginner, 2 = average, 3 = strong. */
    val level: Int,
    /** All of these are needed. */
    val needs: Set<Equipment>,
    val dose: Dose,
    val how: String,
    /** Logged as this activity; only cardio differs from the workout's own activity. */
    val activityId: String? = null,
    /** Fills the whole session, because nobody leaves the pool for jumping jacks. */
    val solo: Boolean = false,
)

/** Built-in exercises. Ids are persisted in the running workout. */
object Exercises {
    private fun reps(range: IntRange, perSide: Boolean = false) = Dose(DoseUnit.REPS, range.first, range.last, perSide)
    private fun seconds(range: IntRange, perSide: Boolean = false) = Dose(DoseUnit.SECONDS, range.first, range.last, perSide)
    private val minutes = Dose(DoseUnit.MINUTES, 5, 60)

    private fun ex(id: String, name: String, pattern: Pattern, level: Int, dose: Dose, how: String, vararg needs: Equipment) =
        Exercise(id, name, pattern, level, needs.toSet(), dose, how)

    private fun cardio(id: String, name: String, level: Int, activityId: String, how: String, vararg needs: Equipment, solo: Boolean = false) =
        Exercise(id, name, CARDIO, level, needs.toSet(), minutes, how, activityId, solo)

    val all: List<Exercise> = listOf(
        // ---- Push
        ex("wall_push_up", "Wall push-ups", PUSH, 1, reps(10..20), "Hands on a wall at chest height, feet a step back. Keep your body straight and bend your elbows."),
        ex("incline_push_up", "Incline push-ups", PUSH, 1, reps(8..15), "Hands on a heavy table or kitchen counter. Lower your chest to the edge with a straight body."),
        ex("push_up", "Push-ups", PUSH, 2, reps(6..25), "Straight line from head to heels, elbows back at 45°. Lower to a fist above the floor."),
        ex("slow_push_up", "Slow push-ups", PUSH, 2, reps(5..12), "Three seconds down, one second up."),
        ex("decline_push_up", "Decline push-ups", PUSH, 3, reps(8..15), "Feet on a sturdy chair against a wall, hands on the floor. Don't let your hips sag."),
        ex("pike_push_up", "Pike push-ups", PUSH, 3, reps(5..12), "Hips high in an upside-down V. Lower the top of your head toward the floor."),
        ex("backpack_press", "Backpack overhead press", PUSH, 1, reps(8..15), "Hold a loaded backpack at your shoulders and press it overhead. Brace your belly so your back doesn't arch."),
        ex("db_floor_press", "Dumbbell floor press", PUSH, 1, reps(8..12), "Lie on the floor with knees bent. Lower until your upper arms touch the floor, then press up.", DUMBBELLS),
        ex("db_shoulder_press", "Dumbbell shoulder press", PUSH, 2, reps(8..12), "Press from your shoulders to straight arms. Ribs down, belly firm.", DUMBBELLS),
        ex("db_bench_press", "Dumbbell bench press", PUSH, 2, reps(8..12), "Shoulder blades pulled together on the bench. Lower to the sides of your chest.", DUMBBELLS, BENCH),
        ex("kb_press", "Kettlebell press", PUSH, 2, reps(6..10, perSide = true), "Bell resting on your forearm, wrist straight. Press up without leaning.", KETTLEBELL),
        ex("bb_bench_press", "Barbell bench press", PUSH, 2, reps(6..10), "Lower the bar to your lower chest and press. Use a rack with safety bars or have someone spot you.", BARBELL, BENCH),
        ex("bb_overhead_press", "Barbell overhead press", PUSH, 3, reps(5..8), "Bar at your collarbones. Squeeze your glutes and press in a straight line past your face.", BARBELL),
        ex("machine_chest_press", "Chest press machine", PUSH, 1, reps(8..12), "Set the seat so the handles are at mid-chest. Push without locking your elbows hard.", MACHINES),
        ex("band_press", "Band chest press", PUSH, 1, reps(10..15), "Band around your upper back, an end in each hand. Press forward and return slowly.", BANDS),
        ex("dips", "Dips", PUSH, 3, reps(5..12), "Lower until your upper arms are parallel to the floor, no deeper. Shoulders stay away from your ears.", DIP_BARS),
        ex("bar_support", "Support hold", PUSH, 2, seconds(15..40), "Hold yourself up on the dip bars with straight arms and your shoulders pushed down.", DIP_BARS),
        ex("ring_push_up", "Ring push-ups", PUSH, 3, reps(6..12), "Rings just above the floor. Keep them close to your body and don't let them drift apart.", RINGS),

        // ---- Pull
        ex("backpack_row", "Backpack rows", PULL, 1, reps(8..15, perSide = true), "One hand on a chair, back flat. Pull a loaded backpack to your hip and lower it slowly."),
        ex("prone_pull", "Floor pull-downs", PULL, 1, reps(8..15), "Lie on your belly, arms stretched ahead. Lift your chest and pull your elbows to your ribs."),
        ex("slow_backpack_row", "Slow heavy backpack rows", PULL, 2, reps(6..12, perSide = true), "Fill the bag with books. Pull to your hip, hold one second, and lower for three."),
        ex("band_row", "Band rows", PULL, 1, reps(10..15), "Sit with straight legs and the band around your feet. Pull to your belly, shoulder blades together.", BANDS),
        ex("band_pull_apart", "Band pull-aparts", PULL, 1, reps(12..20), "Straight arms at chest height. Pull the band apart until it touches your chest.", BANDS),
        ex("db_row", "Dumbbell rows", PULL, 2, reps(8..12, perSide = true), "One hand on a chair or bench, back flat. Pull the weight to your hip.", DUMBBELLS),
        ex("db_reverse_fly", "Dumbbell reverse flys", PULL, 2, reps(10..15), "Hinge forward with a flat back. Lift light weights out to the sides.", DUMBBELLS),
        ex("kb_row", "Kettlebell rows", PULL, 2, reps(8..12, perSide = true), "Hinge with one hand on your knee or a chair. Pull the bell to your hip.", KETTLEBELL),
        ex("bb_row", "Barbell rows", PULL, 3, reps(6..10), "Hinge until your body leans well forward, back flat. Pull the bar to your belly.", BARBELL),
        ex("ring_row", "Ring rows", PULL, 2, reps(6..12), "Lean back with a straight body and pull your chest to the rings. Walk your feet forward to make it harder.", RINGS),
        ex("bar_hang", "Active hang", PULL, 1, seconds(15..40), "Hang from the bar and pull your shoulders away from your ears.", PULL_UP_BAR),
        ex("pull_up_lowering", "Slow pull-up lowering", PULL, 2, reps(3..5), "Step up so your chin is over the bar, then lower yourself for five seconds.", PULL_UP_BAR),
        ex("pull_up", "Pull-ups", PULL, 3, reps(3..10), "From a full hang until your chin passes the bar. No swinging.", PULL_UP_BAR),
        ex("lat_pulldown", "Lat pulldown", PULL, 1, reps(8..12), "Pull the bar to your upper chest and let it rise slowly.", MACHINES),
        ex("seated_row", "Seated cable rows", PULL, 2, reps(8..12), "Sit tall. Pull the handle to your belly without rocking back.", MACHINES),

        // ---- Squat
        ex("chair_squat", "Chair squats", SQUAT, 1, reps(8..15), "Sit down on a chair with control and stand up without your hands."),
        ex("squat", "Squats", SQUAT, 1, reps(10..20), "Hips back, chest up, whole foot on the floor. Knees follow your toes."),
        ex("step_up", "Step-ups", SQUAT, 1, reps(8..12, perSide = true), "Whole foot on a stair. Stand up without pushing off the lower foot."),
        ex("slow_squat", "Slow squats", SQUAT, 2, reps(10..15), "Three seconds down, one second pause at the bottom."),
        ex("backpack_squat", "Backpack squats", SQUAT, 2, reps(10..15), "Hug a full backpack against your chest and squat with your chest up."),
        ex("reverse_lunge", "Reverse lunges", SQUAT, 2, reps(8..12, perSide = true), "Step back and lower your knee to just above the floor. Push through your front heel."),
        ex("wall_sit", "Wall sit", SQUAT, 2, seconds(20..75), "Back flat on the wall, knees at 90°, hands off your legs. Keep breathing."),
        ex("raised_split_squat", "Split squats, back foot raised", SQUAT, 3, reps(6..12, perSide = true), "Back foot on a chair. Lower straight down, most weight on the front foot."),
        ex("single_leg_squat", "Single-leg squats to a chair", SQUAT, 3, reps(4..8, perSide = true), "Stand on one leg, sit back to a chair slowly, and stand up again."),
        ex("db_goblet_squat", "Goblet squats", SQUAT, 2, reps(8..12), "Hold one dumbbell upright against your chest. Elbows go inside your knees.", DUMBBELLS),
        ex("kb_goblet_squat", "Kettlebell goblet squats", SQUAT, 2, reps(8..12), "Hold the bell by the horns at your chest and sit down between your knees.", KETTLEBELL),
        ex("weighted_step_up", "Dumbbell step-ups", SQUAT, 3, reps(8..12, perSide = true), "A dumbbell in each hand, whole foot on the box. Control the way down.", DUMBBELLS, STEP_BOX),
        ex("bb_squat", "Barbell squats", SQUAT, 3, reps(5..8), "Bar on your upper back, belly braced. Use a rack with the safety bars set just below your lowest point.", BARBELL),
        ex("leg_press", "Leg press", SQUAT, 1, reps(10..15), "Lower until your knees are at 90° with your lower back on the pad. Don't lock your knees.", MACHINES),
        ex("ball_wall_squat", "Ball wall squats", SQUAT, 1, reps(10..15), "Ball between your lower back and a wall. Roll down until your thighs are parallel.", STABILITY_BALL),

        // ---- Hinge
        ex("glute_bridge", "Glute bridges", HINGE, 1, reps(12..20), "On your back, feet flat. Lift your hips and hold for two seconds."),
        ex("backpack_deadlift", "Backpack deadlifts", HINGE, 1, reps(10..15), "Backpack close to your legs. Push your hips back with a flat back, then stand tall."),
        ex("single_leg_bridge", "Single-leg bridges", HINGE, 2, reps(8..12, perSide = true), "One leg stretched out. Lift your hips without letting them tilt."),
        ex("single_leg_deadlift", "Single-leg deadlifts", HINGE, 3, reps(6..10, perSide = true), "Tip forward on one leg, the other stretched behind you. Hips stay level."),
        ex("band_hinge", "Band deadlifts", HINGE, 1, reps(12..15), "Stand on the band and hold the ends. Hips back, back flat, stand up tall.", BANDS),
        ex("kb_deadlift", "Kettlebell deadlifts", HINGE, 1, reps(10..12), "Bell between your ankles. Hips back, grip it, and push the floor away.", KETTLEBELL),
        ex("kb_swing", "Kettlebell swings", HINGE, 3, reps(12..20), "Snap your hips forward; the arms only guide the bell to chest height. It's a hinge, not a squat.", KETTLEBELL),
        ex("db_rdl", "Dumbbell Romanian deadlifts", HINGE, 2, reps(8..12), "Soft knees. Slide the weights down your thighs until you feel your hamstrings.", DUMBBELLS),
        ex("bb_deadlift", "Barbell deadlifts", HINGE, 3, reps(4..6), "Bar over the middle of your feet, back flat, belly braced. Push the floor away. Stop if your back rounds.", BARBELL),
        ex("hip_thrust", "Hip thrusts", HINGE, 2, reps(10..15), "Upper back on the bench. Lift your hips until your body is flat like a table.", BENCH),
        ex("ball_leg_curl", "Ball leg curls", HINGE, 2, reps(8..12), "On your back, heels on the ball, hips up. Pull the ball toward you and roll it back.", STABILITY_BALL),
        ex("leg_curl", "Leg curl machine", HINGE, 1, reps(10..12), "Curl the pad toward you and let it back slowly.", MACHINES),

        // ---- Core
        ex("knee_plank", "Knee plank", CORE, 1, seconds(15..40), "Forearms and knees on the floor, straight line from knees to head."),
        ex("dead_bug", "Dead bugs", CORE, 1, reps(6..12, perSide = true), "On your back. Lower the opposite arm and leg while your lower back stays pressed down."),
        ex("bird_dog", "Bird dogs", CORE, 1, reps(6..10, perSide = true), "On hands and knees. Stretch the opposite arm and leg, and hold for three seconds."),
        ex("crunch", "Crunches", CORE, 1, reps(10..20), "Lift your shoulder blades off the floor and lower slowly. Don't pull on your neck."),
        ex("suitcase_carry", "Suitcase carry", CORE, 1, seconds(20..45, perSide = true), "Walk with a heavy bag in one hand and stand perfectly straight."),
        ex("plank", "Plank", CORE, 2, seconds(20..75), "Elbows under your shoulders. Squeeze your glutes and keep breathing."),
        ex("side_plank", "Side plank", CORE, 2, seconds(15..45, perSide = true), "On one forearm, hips stacked and lifted."),
        ex("shoulder_taps", "Shoulder taps", CORE, 2, reps(8..15, perSide = true), "High plank with wide feet. Touch the opposite shoulder without rocking your hips."),
        ex("hollow_hold", "Hollow hold", CORE, 3, seconds(15..40), "On your back, lower back pressed down, shoulders and legs lifted."),
        ex("band_press_out", "Band press-outs", CORE, 2, reps(8..12, perSide = true), "Tie the band to something solid beside you. Press it straight ahead and don't let it turn you.", BANDS),
        ex("med_ball_twist", "Medicine ball twists", CORE, 2, reps(8..12, perSide = true), "Sit leaning back with a long spine. Turn your whole chest to each side.", MEDICINE_BALL),
        ex("kb_carry", "Kettlebell carry", CORE, 2, seconds(20..45, perSide = true), "Walk tall with the bell in one hand. Don't lean.", KETTLEBELL),
        ex("ball_rollout", "Ball rollouts", CORE, 2, reps(8..12), "Kneel with your forearms on the ball. Roll forward as far as your back stays flat.", STABILITY_BALL),
        ex("ab_wheel", "Ab wheel rollouts", CORE, 3, reps(5..10), "From your knees. Roll out only as far as your lower back doesn't sag.", AB_WHEEL),
        ex("ab_wheel_wall", "Ab wheel to a wall", CORE, 2, reps(5..10), "Kneel facing a wall, so it stops the wheel after a short, safe distance.", AB_WHEEL),
        ex("hanging_knee_raise", "Hanging knee raises", CORE, 3, reps(6..12), "Hang still and curl your knees to your chest. Lower slowly.", PULL_UP_BAR),

        // ---- Cardio
        cardio("brisk_walk", "Brisk walk", 1, "walking", "Fast enough to breathe harder, easy enough to talk in full sentences."),
        cardio("run_walk", "Run and walk", 2, "running", "Run for 3 minutes, walk for 1, and repeat. You should still be able to talk."),
        cardio("steady_run", "Steady run", 3, "running", "An even pace. Finish with four 20-second faster stretches."),
        cardio("bike_ride", "Bike ride", 1, "cycling", "An easy gear and quick legs. Add a short hill or a harder minute every five minutes.", BIKE),
        cardio("bike_intervals", "Bike intervals", 3, "cycling", "After 5 easy minutes: 1 minute hard, 2 minutes easy, and repeat.", BIKE),
        cardio("treadmill_incline", "Uphill treadmill walk", 1, "walking", "Set the incline to 4 to 8% and don't hold on to the rails.", TREADMILL),
        cardio("treadmill_intervals", "Treadmill intervals", 2, "running", "2 minutes at a jog, 1 minute faster, and repeat. Clip on the safety key.", TREADMILL),
        cardio("rowing_steady", "Steady rowing", 1, "rowing", "Push with your legs first, then lean back, then pull. Around 20 to 24 strokes a minute.", ROWER),
        cardio("rowing_intervals", "Rowing intervals", 3, "rowing", "1 minute strong, 1 minute easy. Pull harder, not faster.", ROWER),
        cardio("swim", "Swim", 1, "swimming", "Swim one or two lengths, rest for 20 seconds, and repeat. Switch strokes when you get tired.", POOL, solo = true),

        // ---- Agility
        ex("side_shuffle", "Side shuffles", AGILITY, 1, seconds(15..30), "Low hips, three quick steps left, three right. Don't cross your feet."),
        ex("shadow_boxing", "Shadow boxing", AGILITY, 1, seconds(30..60), "Light feet, hands up. Punch the air in twos and threes and keep moving."),
        ex("jacks", "Jumping jacks", AGILITY, 1, seconds(20..40), "Land softly on the balls of your feet and keep an even rhythm."),
        ex("high_knees", "High knees", AGILITY, 2, seconds(20..40), "Run in place with your knees to hip height. Quick, quiet feet."),
        ex("line_hops", "Line hops", AGILITY, 2, seconds(15..30), "Feet together, hop sideways over a line. Low and quiet."),
        ex("mountain_climbers", "Mountain climbers", AGILITY, 2, seconds(20..40), "High plank. Drive your knees forward one after the other, hips low."),
        ex("skater_jumps", "Skater jumps", AGILITY, 3, reps(6..10, perSide = true), "Jump sideways from leg to leg and hold each landing for a second."),
        ex("burpees", "Burpees", AGILITY, 3, reps(6..12), "Hands down, step or jump back, return, and jump up. Keep your belly firm."),
        ex("rope", "Jump rope", AGILITY, 1, seconds(20..60), "Small jumps, wrists turning, elbows by your sides.", JUMP_ROPE),
        ex("rope_sprint", "Fast jump rope", AGILITY, 3, seconds(20..40), "As fast as you can stay clean. Try one leg at a time or double turns.", JUMP_ROPE),
        ex("box_steps", "Quick box steps", AGILITY, 1, seconds(20..40), "Up, up, down, down, as quickly as you can stay in control.", STEP_BOX),
        ex("box_jump", "Box jumps", AGILITY, 3, reps(4..6), "Jump up, land softly with bent knees, and step down. Never jump down.", STEP_BOX),
        ex("med_ball_slam", "Medicine ball slams", AGILITY, 2, reps(8..12), "Reach overhead and throw the ball at the floor. Use a ball that doesn't bounce back hard.", MEDICINE_BALL),

        // ---- Balance
        ex("heel_toe_walk", "Heel-to-toe walk", BALANCE, 1, seconds(20..40), "Walk on a line, heel touching toe. Turn around slowly."),
        ex("one_leg_stand", "One-leg stand", BALANCE, 1, seconds(20..40, perSide = true), "Soft knee, eyes on one fixed point. Keep a wall within reach."),
        ex("standing_leg_lift", "Standing leg lifts", BALANCE, 1, reps(8..12, perSide = true), "Stand on one leg and lift the other to the side, slowly and without leaning."),
        ex("one_leg_head_turns", "One-leg stand with head turns", BALANCE, 2, seconds(20..40, perSide = true), "Look slowly left and right while you balance."),
        ex("one_leg_reach", "One-leg reaches", BALANCE, 2, reps(6..10, perSide = true), "Stand on one leg and tap the floor in front, beside and behind you with the other."),
        ex("one_leg_eyes_closed", "One-leg stand, eyes closed", BALANCE, 3, seconds(10..30, perSide = true), "Stand in a corner so you can catch yourself."),
        ex("ball_sit_march", "Ball marches", BALANCE, 1, reps(8..12, perSide = true), "Sit tall on the ball and lift one foot at a time.", STABILITY_BALL),

        // ---- Mobility
        ex("cat_cow", "Cat and cow", MOBILITY, 1, reps(8..12), "On hands and knees. Round your back, then let it sink. Move with your breath."),
        ex("hip_flexor", "Hip flexor stretch", MOBILITY, 1, seconds(30..45, perSide = true), "Kneel on one knee, tuck your tailbone, and shift forward."),
        ex("hamstring", "Hamstring stretch", MOBILITY, 1, seconds(30..45, perSide = true), "Heel on a low step, back flat, lean forward from your hips."),
        ex("figure_four", "Figure four stretch", MOBILITY, 1, seconds(30..45, perSide = true), "On your back, ankle on the other knee. Pull the leg toward you."),
        ex("door_chest", "Chest stretch at a door", MOBILITY, 1, seconds(30..45, perSide = true), "Forearm on the door frame. Turn your body away gently."),
        ex("ankle_rocks", "Ankle rocks", MOBILITY, 1, reps(8..12, perSide = true), "Push your knee forward over your toes while your heel stays down."),
        ex("calf_stretch", "Calf stretch", MOBILITY, 1, seconds(30..45, perSide = true), "Hands on a wall, back leg straight, heel down. Lean in until you feel your calf."),
        ex("childs_pose", "Child's pose", MOBILITY, 1, seconds(30..60), "Kneel, sit back on your heels, and stretch your arms ahead on the floor. Breathe into your back."),
        ex("thread_needle", "Thread the needle", MOBILITY, 1, reps(6..10, perSide = true), "On hands and knees. Slide one arm under your body, then open it to the ceiling."),
        ex("lunge_rotation", "Lunge with rotation", MOBILITY, 2, reps(5..8, perSide = true), "Long lunge, hands beside your front foot. Turn and reach one arm to the ceiling."),
        ex("deep_squat", "Deep squat hold", MOBILITY, 2, seconds(20..45), "Sink as low as you can with your heels down. Hold on to a door frame if you need to."),
        ex("down_dog", "Downward dog", MOBILITY, 2, seconds(20..45), "Hips high, long back. Bend your knees a little if your hamstrings are tight."),
        ex("band_pass", "Band shoulder passes", MOBILITY, 2, reps(8..12), "Wide grip, straight arms. Bring the band over your head to your back and return.", BANDS),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): Exercise? = byId[id]

    /** Exercises that [equipment] allows. */
    fun possibleWith(equipment: Set<Equipment>): List<Exercise> = all.filter { equipment.containsAll(it.needs) }
}
