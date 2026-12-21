package com.levelupirl.domain.assessment

import kotlin.math.abs
import kotlin.random.Random

/**
 * Procedural puzzles: they never run out and contain no copyrighted test material.
 * Difficulty rises with the question index.
 */
internal object Generators {

    // ---- Number sequences ---------------------------------------------------

    fun sequence(random: Random, index: Int): Question {
        val kind = when {
            index < 2 -> random.nextInt(2)
            index < 5 -> 2 + random.nextInt(3)
            else -> 4 + random.nextInt(3)
        }
        val all: List<Int> = when (kind) {
            0 -> { // arithmetic
                val a = random.nextInt(1, 20); val d = random.nextInt(2, 9)
                List(6) { a + d * it }
            }
            1 -> { // geometric
                val a = random.nextInt(1, 5); val r = random.nextInt(2, 4)
                List(6) { a * pow(r, it) }
            }
            2 -> { // growing differences
                val a = random.nextInt(1, 10); val d = random.nextInt(1, 4)
                List(6) { i -> a + (0 until i).sumOf { d + it } }
            }
            3 -> { // alternating steps
                val a = random.nextInt(1, 15); val p = random.nextInt(2, 8)
                val q = random.nextInt(-5, 10).let { if (it == p || it == 0) p + 3 else it }
                List(6) { i -> a + (0 until i).sumOf { if (it % 2 == 0) p else q } }
            }
            4 -> { // squares plus a constant
                val c = random.nextInt(-3, 6); val s = random.nextInt(1, 4)
                List(6) { (it + s) * (it + s) + c }
            }
            5 -> { // Fibonacci-like
                val a = random.nextInt(1, 6); val b = random.nextInt(a, a + 6)
                generateSequence(a to b) { (x, y) -> y to x + y }.take(6).map { it.first }.toList()
            }
            else -> { // double then add
                val a = random.nextInt(1, 4); val add = random.nextInt(1, 4)
                generateSequence(a) { it * 2 + add }.take(6).toList()
            }
        }
        return Question(
            prompt = "What comes next?\n" + all.take(5).joinToString(", ") + ", ?",
            options = numericOptions(all[5], random),
            points = listOf(1, 0, 0, 0),
        ).shuffled(random)
    }

    // ---- Ordering logic -----------------------------------------------------

    private val names = listOf("Ada", "Bram", "Cleo", "Dario", "Esme", "Finn", "Gwen", "Hugo", "Iris", "Jonas")

    private data class Trait(val more: String, val less: String, val most: String, val least: String)

    private val traits = listOf(
        Trait("taller", "shorter", "tallest", "shortest"),
        Trait("older", "younger", "oldest", "youngest"),
        Trait("faster", "slower", "fastest", "slowest"),
        Trait("richer", "poorer", "richest", "poorest"),
    )

    fun ordering(random: Random, index: Int): Question {
        val n = when {
            index < 3 -> 3
            index < 6 -> 4
            else -> 5
        }
        val people = names.shuffled(random).take(n) // people[0] has the most of the trait
        val trait = traits.random(random)
        val clues = (0 until n - 1).map { i ->
            if (random.nextBoolean()) "${people[i]} is ${trait.more} than ${people[i + 1]}."
            else "${people[i + 1]} is ${trait.less} than ${people[i]}."
        }.shuffled(random)
        val (ask, answer) = when (random.nextInt(3)) {
            0 -> "Who is the ${trait.most}?" to people.first()
            1 -> "Who is the ${trait.least}?" to people.last()
            else -> "Who is the second ${trait.most}?" to people[1]
        }
        val distractors = (people - answer).shuffled(random).take(3)
        return Question(
            prompt = clues.joinToString(" ") + "\n" + ask,
            options = listOf(answer) + distractors,
            points = listOf(1) + distractors.map { 0 },
        ).shuffled(random)
    }

    // ---- Word problems ------------------------------------------------------

    fun wordProblem(random: Random, index: Int): Question {
        val (text, answer) = when ((index + random.nextInt(2)) % 8) {
            0 -> {
                val speed = random.nextInt(4, 13) * 10; val h = random.nextInt(2, 6)
                "A train travels at $speed km/h. How many kilometres does it travel in $h hours?" to speed * h
            }
            1 -> {
                val price = random.nextInt(2, 9); val n = random.nextInt(3, 9); val paid = (price * n / 10 + 1) * 10
                "You buy $n notebooks at $price coins each and pay with $paid coins. How much change do you get?" to paid - price * n
            }
            2 -> {
                val pct = listOf(10, 20, 25, 50).random(random); val base = random.nextInt(2, 20) * 20
                "A jacket costs $base coins. It's on sale for $pct% off. What is the sale price?" to base - base * pct / 100
            }
            3 -> {
                val ben = random.nextInt(4, 12); val k = random.nextInt(2, 4); val y = random.nextInt(3, 10)
                "Anna is $k times as old as Ben. Ben is $ben. How old will Anna be in $y years?" to ben * k + y
            }
            4 -> {
                val workers = random.nextInt(2, 5); val days = random.nextInt(2, 7) * 2
                "$workers gardeners plant a field in $days days. How many days would ${workers * 2} gardeners need at the same pace?" to days / 2
            }
            5 -> {
                val a = random.nextInt(2, 6); val b = random.nextInt(2, 6); val total = (a + b) * random.nextInt(3, 9)
                "Red and blue marbles are in the ratio $a:$b. There are $total marbles. How many are red?" to total / (a + b) * a
            }
            6 -> {
                val cows = random.nextInt(1, 4); val chickens = random.nextInt(4, 15)
                val heads = cows + chickens; val legs = 4 * cows + 2 * chickens
                "A farm has chickens and cows: $heads heads and $legs legs in total. How many chickens are there?" to chickens
            }
            else -> {
                val every = listOf(5, 10, 12, 15, 20).random(random)
                "A bus leaves every $every minutes, the first at 8:00. How many buses leave from 8:00 to 9:00, counting both?" to 60 / every + 1
            }
        }
        return Question(text, numericOptions(answer, random), listOf(1, 0, 0, 0)).shuffled(random)
    }

    // ---- Helpers ------------------------------------------------------------

    /** The correct answer first, then three plausible, distinct distractors (negative only near a negative answer). */
    fun numericOptions(answer: Int, random: Random): List<String> {
        val reach = maxOf(2, abs(answer) / 10) + 2
        // A finite pool, so this always ends: at least [reach] (4 or more) values above the answer qualify.
        val pool = (answer - reach..answer + reach).filter { it != answer && (it >= 0 || answer < 0) }
        return (listOf(answer) + pool.shuffled(random).take(3)).map { it.toString() }
    }

    private fun pow(base: Int, exp: Int): Int = (1..exp).fold(1) { acc, _ -> acc * base }
}
