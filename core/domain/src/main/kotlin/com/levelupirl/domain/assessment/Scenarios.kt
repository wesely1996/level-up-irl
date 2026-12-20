package com.levelupirl.domain.assessment

/**
 * Situational-judgment items. Best response = 2 points, reasonable = 1, unhelpful = 0.
 * Written for this app; not taken from any published test.
 */
internal object Scenarios {
    private fun s(prompt: String, best: String, ok: String, vararg poor: String) =
        Question(prompt, listOf(best, ok) + poor, listOf(2, 1) + poor.map { 0 })

    val empathy = listOf(
        s(
            "A friend tells you they didn't get the job they really wanted.",
            "Ask how they're feeling and listen before offering any advice.",
            "Tell them about a time you were rejected too.",
            "Say there are plenty of other jobs out there.",
            "Change the subject to cheer them up.",
        ),
        s(
            "A coworker seems unusually quiet and withdrawn this week.",
            "Find a private moment to ask if they're okay, without pushing.",
            "Mention it to them casually in front of the team.",
            "Assume they're annoyed with you and keep your distance.",
            "Ignore it; it's not your business.",
        ),
        s(
            "Your sibling is stressed about an exam and snaps at you.",
            "Stay calm, and later say you noticed they're stressed and offer help.",
            "Leave them alone for the rest of the day.",
            "Snap back so they know it's not okay.",
            "Tell your parents about it.",
        ),
        s(
            "A new person at a gathering is standing alone.",
            "Walk over, introduce yourself and include them in a conversation.",
            "Smile at them from across the room.",
            "Wait for them to approach someone.",
            "Point them out to your friends and laugh.",
        ),
        s(
            "A friend cancels plans last minute for the third time.",
            "Tell them honestly how it makes you feel and ask if something is going on.",
            "Say it's fine, but quietly stop inviting them.",
            "Post a vague complaint about flaky friends online.",
            "Cancel on them next time to make a point.",
        ),
        s(
            "Someone you know just lost a pet.",
            "Acknowledge their loss and ask if they'd like to talk about their pet.",
            "Send a short message saying you're sorry.",
            "Suggest they get a new pet soon.",
            "Avoid the topic so you don't make them sad.",
        ),
    )

    val regulation = listOf(
        s(
            "Someone cuts in front of you in a long queue.",
            "Calmly and politely point out that the queue starts behind you.",
            "Sigh loudly so they notice.",
            "Shout at them to get to the back.",
            "Cut in front of someone else to even it out.",
        ),
        s(
            "You receive harsh criticism on work you're proud of.",
            "Take a moment, then look for what is useful in the feedback.",
            "Accept it silently and feel bad for the rest of the day.",
            "Reply immediately and defend every point.",
            "Decide the critic just doesn't like you.",
        ),
        s(
            "You're about to give a presentation and feel very nervous.",
            "Take slow breaths and remind yourself you prepared well.",
            "Distract yourself with your phone until it's your turn.",
            "Ask someone else to present instead.",
            "Tell the audience you'll probably mess it up.",
        ),
        s(
            "A game you're playing keeps going wrong and you're getting angry.",
            "Notice the frustration, take a short break, then come back.",
            "Keep playing, hoping your luck changes.",
            "Throw the controller.",
            "Blame the people you're playing with.",
        ),
        s(
            "You made a mistake that caused problems for your team.",
            "Own it, explain what happened and suggest how to fix it.",
            "Fix it quietly and hope nobody notices.",
            "Point out that others also made mistakes.",
            "Stay home the next day to avoid the team.",
        ),
        s(
            "You're craving junk food late at night despite a health goal.",
            "Pause, drink some water and check whether you're actually hungry.",
            "Eat a small portion and move on.",
            "Eat the whole bag and give up on the goal.",
            "Skip breakfast tomorrow to compensate.",
        ),
    )
}
