package org.navgurukul.grammarpower.domain

/** What a share card shows, and the text that goes with it. Pure Kotlin so it can be unit tested. */
data class Share(
    val kind: String,          // badge | result | streak | tip | invite
    val emoji: String,
    val title: String,
    val subtitle: String,
    val text: String,
)

/** Badges on the Progress tab. Each is earned once a number reaches its goal. */
data class Milestone(val emoji: String, val title: String, val goal: Int, val value: Int) {
    val earned: Boolean get() = value >= goal
    val fraction: Float get() = (value.toFloat() / goal).coerceIn(0f, 1f)
}

object Milestones {
    fun of(p: Progress, totalLessons: Int): List<Milestone> {
        val best = maxOf(p.bestStreak, p.streak)
        val threeStar = p.best.count { it.value >= 95 }
        return listOf(
            Milestone("🌱", "First lesson", 1, p.lessonsDone),
            Milestone("🔥", "3-day streak", 3, best),
            Milestone("✍️", "100 answers", 100, p.answered),
            Milestone("📘", "5 lessons", 5, p.lessonsDone),
            Milestone("🗓️", "7-day streak", 7, best),
            Milestone("⭐", "5 perfect scores", 5, threeStar),
            Milestone("🧠", "50 mastered", 50, p.mastered),
            Milestone("📚", "15 lessons", 15, p.lessonsDone),
            Milestone("⚡", "1000 answers", 1000, p.answered),
            Milestone("🚀", "30-day streak", 30, best),
            Milestone("🏆", "All lessons", totalLessons.coerceAtLeast(1), p.lessonsDone),
            Milestone("👑", "200 mastered", 200, p.mastered),
        )
    }
}

/** Sharing, inviting and asking for a rating: the parts that help Grammar Power spread. */
object Growth {
    const val APP_ID = "org.navgurukul.grammarpower"
    /**
     * The quiet "Rate on Play" card on Home (never a pop-up, never mid-lesson): after [RATE_MIN_OPENS] opens and
     * [RATE_MIN_ROUNDS] finished rounds. "Not now" waits [RATE_WAIT_OPENS] more opens; it stops for good after a
     * rating or [RATE_MAX_NOT_NOW] "Not now"s.
     */
    const val RATE_MIN_OPENS = 3
    const val RATE_MIN_ROUNDS = 2
    const val RATE_WAIT_OPENS = 5
    const val RATE_MAX_NOT_NOW = 2

    /** The plain Play link, with no tracking tags, so it reads cleanly in a chat. */
    const val PLAY_LINK = "https://play.google.com/store/apps/details?id=$APP_ID"

    /** Every shared text: the English line and the Play link, then the same short line in Hindi. */
    const val HINDI_LINE = "मुफ़्त अंग्रेज़ी ग्रामर, हिंदी में समझाकर। कोई विज्ञापन नहीं।"
    private fun withLink(english: String) = "$english $PLAY_LINK\n$HINDI_LINE"

    fun shouldAskRating(p: Progress): Boolean =
        !p.rated && p.rateNotNow < RATE_MAX_NOT_NOW && p.opens >= RATE_MIN_OPENS && p.sessions >= RATE_MIN_ROUNDS && p.opens >= p.rateNextAt

    fun opened(p: Progress) = p.copy(opens = p.opens + 1)
    fun rated(p: Progress) = p.copy(rated = true)
    fun notNow(p: Progress) = p.copy(rateNotNow = p.rateNotNow + 1, rateNextAt = p.opens + RATE_WAIT_OPENS)

    fun earned(p: Progress, total: Int): Set<String> = Milestones.of(p, total).filter { it.earned }.map { it.title }.toSet()

    fun newBadges(before: Set<String>, p: Progress, total: Int): List<Milestone> =
        Milestones.of(p, total).filter { it.earned && it.title !in before }

    fun badge(m: Milestone, lessons: Int) = Share(
        "badge", m.emoji, m.title, "Badge earned in Grammar Power",
        withLink("I just earned the ${m.emoji} \"${m.title}\" badge in Grammar Power! $lessons English grammar ${if (lessons == 1) "lesson" else "lessons"} done so far. Learn with me, free:"),
    )

    fun result(lesson: String, percent: Int, stars: Int, streak: Int): Share {
        val sub = buildList {
            add("$percent% correct")
            if (streak > 1) add("🔥 $streak-day streak")
        }.joinToString(" · ")
        return Share(
            "result", if (stars >= 2) "🎉" else "💪", lesson, sub,
            withLink("I scored $percent% on \"$lesson\" in Grammar Power${if (streak > 1) ", $streak days in a row" else ""}. Can you beat me? Free English grammar practice:"),
        )
    }

    fun streak(days: Int, lessons: Int) = Share(
        "streak", "🔥", "$days-day streak", "$lessons grammar lessons done",
        withLink("$days days in a row practising English grammar with Grammar Power 🔥 Join me, it's free:"),
    )

    fun tip(lesson: String, tip: String) = Share(
        "tip", "💡", tip, "From \"$lesson\"",
        withLink("English grammar tip: $tip Learn more with Grammar Power, free:"),
    )

    fun invite(lessons: Int) = Share(
        "invite", "📘", "Learn English grammar with me", "Free · 30 lessons · no ads",
        withLink(
            (if (lessons > 0) "I've done $lessons English grammar lessons in Grammar Power. " else "") +
                "It's free, with no ads: tenses, a/an/the, modals, active-passive and more, explained in English, Hinglish, Hindi, Marathi or Gujarati, with practice and tests. Get it here:",
        ),
    )
}
