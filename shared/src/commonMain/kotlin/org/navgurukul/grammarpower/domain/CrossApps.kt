package org.navgurukul.grammarpower.domain

/**
 * What Grammar Power hands NavGurukul's other English apps, so a link to them carries on from what the learner just did:
 *
 * - Ella (speaking): `ellatutor://practice/lesson?w=went&w=saw&src=grammarpower&lesson=Past%20Simple&lang=hi` opens a
 *   talk where the learner says each of the lesson's [ellaWords] in a sentence of their own. Ella versions without
 *   that link don't answer it (Android checks before sending), and then Ella just opens.
 * - Word Power (vocabulary): `wordpower://topic/<group>?src=grammarpower` opens the topic of words that goes with the
 *   lesson ([wordTopic]) or with the learner's interest ([themeTopic]). Older versions just open.
 *
 * Kept free of Android classes so it can be unit tested.
 */
object CrossApps {
    const val SOURCE = "grammarpower"

    /**
     * For each lesson, a few words or short phrases that use its grammar, for the learner to say in sentences with Ella.
     * Lower-case English letters, with a space, hyphen or apostrophe between words; at most [ELLA_MAX] and
     * [ELLA_CHARS] characters each (Ella's own limits).
     */
    val ellaWords: Map<String, List<String>> = mapOf(
        "nouns-pronouns" to listOf("he", "she", "they", "it"),
        "articles" to listOf("a", "an", "the"),
        "be-verbs" to listOf("am", "is", "are", "was", "were"),
        "there-is-are" to listOf("there is", "there are", "there was"),
        "has-have" to listOf("has", "have", "had"),
        "this-that" to listOf("this", "that", "these", "those"),
        "possessive-s" to listOf("my friend's", "my mother's", "the name of"),
        "singular-plural" to listOf("children", "people", "women", "boxes"),
        "some-any-much-many" to listOf("some", "any", "much", "many"),
        "prepositions-place" to listOf("in", "on", "under", "next to", "between"),
        "prepositions-time" to listOf("at", "on", "in", "since", "for"),
        "present-simple" to listOf("usually", "every day", "always", "never"),
        "present-continuous" to listOf("am doing", "is working", "are going", "right now"),
        "imperatives" to listOf("please", "don't", "let's"),
        "past-simple" to listOf("went", "saw", "ate", "bought", "didn't go"),
        "past-continuous" to listOf("was doing", "were playing", "when", "while"),
        "future-simple" to listOf("will", "going to", "won't"),
        "questions" to listOf("what", "where", "why", "how", "do you", "did you"),
        "negatives" to listOf("don't", "doesn't", "didn't", "isn't", "never"),
        "comparatives" to listOf("better", "bigger", "the best", "more than"),
        "ed-ing-adjectives" to listOf("bored", "boring", "tired", "tiring", "excited", "exciting"),
        "prepositions-movement" to listOf("to", "into", "across", "through", "along"),
        "present-perfect" to listOf("have been", "has gone", "have never", "already", "yet"),
        "present-perfect-continuous" to listOf("have been working", "has been raining", "since", "for"),
        "past-perfect" to listOf("had already", "had finished", "before", "by the time"),
        "used-to" to listOf("used to", "didn't use to"),
        "modals" to listOf("can", "could", "should", "must", "might"),
        "subject-verb-agreement" to listOf("he goes", "she has", "everyone is", "they are"),
        "adverbs" to listOf("quickly", "well", "slowly", "carefully"),
        "too-enough" to listOf("too", "enough", "too much", "not enough"),
        "relative-clauses" to listOf("who", "which", "that", "where"),
        "conjunctions" to listOf("because", "but", "so", "although"),
        "future-continuous-perfect" to listOf("will be doing", "will have finished", "by next year"),
        "active-passive" to listOf("was made", "is used", "was built", "by"),
        "causative" to listOf("got it repaired", "had it cleaned", "get my hair cut"),
        "direct-indirect" to listOf("said that", "told me", "asked if"),
        "conditionals" to listOf("if", "unless", "would", "will"),
        "gerunds-infinitives" to listOf("enjoy", "want to", "decided to", "good at"),
        "question-tags" to listOf("isn't it", "don't you", "aren't you", "didn't he"),
        "common-mistakes" to listOf("since", "for", "advice", "information", "each other"),
        "modals-past" to listOf("should have", "could have", "must have", "might have"),
        "wishes" to listOf("i wish", "if only"),
        "phrasal-verbs" to listOf("give up", "look after", "turn off", "find out", "pick up"),
        "choosing-tenses" to listOf("yesterday", "since", "right now", "tomorrow", "already"),
        "polite-english" to listOf("could you", "would you", "may i", "please"),
        "confusing-pairs" to listOf("say", "tell", "speak", "talk", "borrow", "lend"),
        "formal-connectors" to listOf("however", "therefore", "despite", "although"),
        "natural-english" to listOf("get back to you", "let me check", "sounds good"),
        "embedded-questions" to listOf("do you know", "could you tell me", "i wonder"),
        "modals-deduction" to listOf("must be", "can't be", "might be"),
        "countable-uncountable" to listOf("advice", "information", "luggage", "furniture"),
        "dependent-prepositions" to listOf("good at", "interested in", "afraid of", "depend on"),
        "reporting-verbs" to listOf("suggested", "advised", "refused", "promised"),
        "had-better-would-rather" to listOf("had better", "would rather", "it's time"),
        "mixed-conditionals" to listOf("unless", "in case", "if i had", "would be"),
        "participle-clauses" to listOf("having finished", "walking home", "seen from"),
        "advanced-passive" to listOf("it is said", "is believed", "is thought"),
        "inversion-emphasis" to listOf("never have i", "not only", "hardly"),
        "cleft-sentences" to listOf("it was", "what i need", "the reason why"),
        "quantifiers-determiners" to listOf("each", "every", "either", "neither", "both"),
    )
    const val ELLA_MAX = 8
    const val ELLA_CHARS = 24
    private val ELLA_WORD = Regex("^[a-z]+(?:[ '-][a-z]+)*$")

    /** A lesson's words for Ella, checked as Ella checks them; empty for a lesson without any. */
    fun ellaWordsFor(topicId: String?): List<String> =
        ellaWords[topicId].orEmpty().map { it.trim().lowercase() }.filter { it.length <= ELLA_CHARS && ELLA_WORD.matches(it) }.distinct().take(ELLA_MAX)

    /** Word Power's topics (its `group` slugs) and their names there. */
    val wordPowerTopics: Map<String, String> = mapOf(
        "feelings" to "Feelings", "character" to "People & character", "family" to "Family & friends",
        "body" to "Body & health", "food" to "Food & cooking", "home" to "Home & things", "nature" to "Nature & weather",
        "animals" to "Animals", "places" to "Town & travel", "school" to "School & study", "work" to "Work & jobs",
        "money" to "Money & shopping", "talk" to "Talking & opinions", "mind" to "Thinking & ideas",
        "change" to "Change & results", "society" to "Society & news", "science" to "Science & tech",
        "fun" to "Sports & free time", "time" to "Time & daily life", "describe" to "Describing things",
        "actions" to "Everyday actions",
    )

    /** The Word Power topic whose words a lesson's grammar is most used with. Lessons with no clear match have none. */
    val wordTopic: Map<String, String> = mapOf(
        "nouns-pronouns" to "family", "has-have" to "family", "possessive-s" to "family",
        "there-is-are" to "home", "this-that" to "home", "prepositions-place" to "home", "causative" to "home",
        "singular-plural" to "animals",
        "some-any-much-many" to "food", "imperatives" to "food", "countable-uncountable" to "food",
        "prepositions-time" to "time", "present-simple" to "time",
        "present-continuous" to "fun", "gerunds-infinitives" to "fun",
        "past-simple" to "actions", "phrasal-verbs" to "actions",
        "future-simple" to "nature",
        "comparatives" to "describe", "adverbs" to "describe", "too-enough" to "describe",
        "ed-ing-adjectives" to "feelings", "wishes" to "feelings",
        "prepositions-movement" to "places", "embedded-questions" to "places",
        "present-perfect" to "change",
        "used-to" to "school",
        "modals" to "body", "had-better-would-rather" to "body",
        "relative-clauses" to "character",
        "questions" to "talk", "direct-indirect" to "talk", "confusing-pairs" to "talk", "reporting-verbs" to "talk",
        "conditionals" to "mind", "modals-deduction" to "mind", "mixed-conditionals" to "mind",
        "active-passive" to "society", "advanced-passive" to "society",
        "polite-english" to "work", "natural-english" to "work", "formal-connectors" to "work",
    )

    /** The Word Power topic for each interest theme (themes.csv ids). */
    val themeTopic: Map<String, String> = mapOf(
        "cricket" to "fun", "movies" to "fun", "kitchen" to "food", "tech" to "science", "science" to "science",
        "interview" to "work", "office" to "work", "recent" to "society", "college" to "school", "travel" to "places",
        "money" to "money", "health" to "body", "village" to "nature",
    )

    /** Lesson titles go to Ella as they are, when they are this plain; anything else is left out. */
    private val TITLE = Regex("^[A-Za-z0-9 ,:'?&()/.-]{1,64}$")

    /** The link that opens Ella into a talk on [words] from the lesson called [lesson]. */
    fun ellaUri(words: List<String>, lesson: String?, lang: String?): String = buildString {
        append("ellatutor://practice/lesson?")
        words.forEach { append("w=").append(encode(it)).append('&') }
        append("src=").append(SOURCE)
        lesson?.trim()?.takeIf { TITLE.matches(it) }?.let { append("&lesson=").append(encode(it)) }
        if (!lang.isNullOrBlank() && lang != "en") append("&lang=").append(lang)
    }

    /** The link that opens a Word Power topic. */
    fun wordPowerUri(group: String): String = "wordpower://topic/$group?src=$SOURCE"

    /** Percent-encodes everything but unreserved characters (RFC 3986), as UTF-8. */
    fun encode(s: String): String = buildString {
        s.encodeToByteArray().forEach { b ->
            val c = b.toInt() and 0xFF
            if (c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code || c.toChar() in "-._~") append(c.toChar())
            else append('%').append(HEX[c shr 4]).append(HEX[c and 15])
        }
    }
    private const val HEX = "0123456789ABCDEF"
}

/**
 * Links other NavGurukul apps (Word Power) open Grammar Power with: `grammarpower://lesson/<topic id>` opens that
 * lesson. Anything else is ignored.
 */
object AppLinks {
    private val LINK = Regex("^grammarpower://lesson/([a-z0-9-]{1,40})(?:[?#].*)?$")

    /** The lesson id a link asks for, or null. */
    fun lesson(uri: String?): String? = uri?.trim()?.let { LINK.find(it)?.groupValues?.get(1) }

    /** The app that sent a link (`src`), for analytics: a short plain name, or "other". */
    fun source(uri: String?): String =
        uri?.let { Regex("[?&]src=([a-z]{1,20})(&|$)").find(it)?.groupValues?.get(1) } ?: "other"
}
