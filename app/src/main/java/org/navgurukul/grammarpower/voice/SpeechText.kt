package org.navgurukul.grammarpower.voice

/**
 * The text NavGurukul's voice is given to read. [forVoice] runs the app's own clean-up ([appStep]: blanks, symbols,
 * quote marks, numbers as English words) and then [textStep], the exact clean-up every line of the voice's training
 * went through. Without it the voice hears text it never learned (a line with no full stop, a bracket), and words
 * come out wrong. The phone's own voice still gets the plain text, as before.
 */
object SpeechText {
    /** What the voice reads for [text]. Run on every line, single words included. */
    fun forVoice(text: String): String = textStep(appStep(text))

    /** Words in [text], for telling a lone word from a sentence. */
    fun words(text: String): Int = WORD.findAll(text).count()

    // The voice pack's text step (TEXT_STEP.md, `text_step_rewrite` of the voice's training code), rule by rule.
    // Python's \s and str.split() know Unicode spaces; Java's \s doesn't, so they are listed.
    private const val WS = "[\\s\\u0085\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000]"
    private val DOTS = Regex("\u2026|\\.{2,}")
    private val DOTS_AT_END = Regex("$WS*\u2026$WS*$")
    private val DOTS_BEFORE_MARK = Regex("$WS*\u2026$WS*(?=[.?!,;:])")
    private val DOTS_ELSEWHERE = Regex("$WS*\u2026$WS*")
    private val QUOTES_AND_BRACKETS = Regex("[\"\u201C\u201D\u201E\u00AB\u00BB\u2018()\\[\\]{}]")
    private val SPACES = Regex("$WS+")

    /** The voice's training clean-up, unchanged: must turn every `typed` of text_step_vectors.json into `cleaned`. */
    fun textStep(text: String): String {
        var t = text.replace('\u0964', '.').replace('\u0965', '.') // 1. the Hindi full stops, single and double
        t = DOTS.replace(t, "\u2026") // 2. three dots, typed either way
        t = DOTS_AT_END.replace(t, ".") // 3. at the end: a full stop
        t = DOTS_BEFORE_MARK.replace(t, "") // 4. before another mark: nothing
        t = DOTS_ELSEWHERE.replace(t, ", ") // 5. anywhere else: a comma
        t = QUOTES_AND_BRACKETS.replace(t, "") // 6. quote marks and brackets
        t = t.replace('\u2019', '\'') // 7. it’s -> it's
        t = t.split(SPACES).filter { it.isNotEmpty() }.joinToString(" ") // 8. one space between words
        if (t.isNotEmpty() && t.last() !in ".?!") t = t.trimEnd(' ', ',', ';', ':', '-') + "." // 9. always an end mark
        return t
    }

    private val WORD = Regex("[\\p{L}\\p{N}]+(?:['\u2019][\\p{L}]+)*")
    private val DEVANAGARI = Regex("[\u0900-\u097F]")
    private val BLANK = Regex("_{2,}")
    private val LONE_QUOTE = Regex("(?<!\\p{L})['\u2018\u2019\u201B]|['\u2018\u2019\u201B](?!\\p{L})")
    private val DASH_AFTER_MARK = Regex("([.?!])$WS*[\u2014\u2013]$WS*")
    private val DASH = Regex("$WS*[\u2014\u2013]$WS*|$WS+-$WS+")
    private val ARROW = Regex("$WS*[\u2192\u21D2\u279C]$WS*")
    private val SLASH_WORDS = Regex("(?<=\\p{L})$WS*/$WS*(?=\\p{L})")
    private val NOISE = Regex("[*#~^|<>@_\\\\/=+]")
    // Emoji and other pictures, with the joiners and variation marks that come with them.
    private val PICTURES = Regex("[\\p{So}\\p{Cs}\\p{Co}\\x{1F3FB}-\\x{1F3FF}\u200D\uFE0E\uFE0F\u20E3]")

    /**
     * The app's clean-up before the text step: what the voice can't read, or would read in Hindi.
     * - a blank ("___") is read as "blank", as the phone's voice did;
     * - emoji and symbols go; "&", "%", "°C", "₹", "=", "+" and "/" between words become words;
     * - a quote mark around a word goes ('tell' -> tell); an apostrophe inside one stays (it's);
     * - in English, numbers become English words: the voice reads a bare "2" the Hindi way ("do").
     */
    fun appStep(text: String): String {
        var t = BLANK.replace(text, " blank ")
        t = t.replace("&", " and ").replace("°C", " degrees Celsius").replace("°F", " degrees Fahrenheit").replace("°", " degrees")
        t = ARROW.replace(t, ", ")
        t = DASH_AFTER_MARK.replace(t, "$1 ")
        if (DEVANAGARI.containsMatchIn(t)) {
            t = DASH.replace(t, ", ")
        } else {
            t = Numbers.say(t) // before dashes, so "5-10" can still be "five to ten"
            t = DASH.replace(t, ", ")
        }
        t = t.replace("\u20B9", " rupees ").replace("%", " percent ")
        t = SLASH_WORDS.replace(t, " or ")
        t = t.replace(" = ", " means ").replace(" + ", " plus ")
        t = PICTURES.replace(t, " ")
        t = NOISE.replace(t, " ")
        t = LONE_QUOTE.replace(t, "")
        return t.trimStart { it.isWhitespace() || it in ",;:." } // a line that began with an arrow or a dash
    }
}

/** Numbers in English text as English words, the way an Indian English speaker reads them aloud. */
internal object Numbers {
    private val ONES = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
        "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    /** Words that make a following four-digit number a year ("in 2019", "since 1995"). */
    private val YEAR_WORDS = setOf(
        "in", "since", "by", "until", "till", "from", "of", "year", "before", "after", "around", "during", "to", "and",
        "or", "between", "born", "the", "early", "late", "mid", "summer", "winter", "january", "february", "march",
        "april", "may", "june", "july", "august", "september", "october", "november", "december",
    )

    private val TIME = Regex("(?<![\\d:])(\\d{1,2}):(\\d{2})(?![\\d:])")
    private val AM_PM = Regex("(?<=\\d)\\s*([ap])\\.\\s?m\\.?(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val RUPEES = Regex("(?:\u20B9|\\bRs\\.?)\\s?(\\d(?:[\\d,]*\\d)?(?:\\.\\d+)?)(\\s*(?:rupees?|/-))?", RegexOption.IGNORE_CASE)
    private val RANGE = Regex("(?<=\\d)\\s*[-\u2013\u2014]\\s*(?=\\d)")
    private val THOUSANDS_K = Regex("(\\d)[kK](?!\\p{L})")
    private val LETTER_DIGIT = Regex("(?<=\\p{L})(?=\\d)")
    private val DIGIT_LETTER = Regex("(?<=\\d)(?=\\p{L})(?!(?:st|nd|rd|th|s)(?!\\p{L}))")
    private val NUMBER = Regex(
        "(\\d{1,3}(?:,\\d{2,3})+|\\d+)(\\.\\d+)?(st|nd|rd|th|s)?(\\s*%)?",
    )
    private val LAST_WORD = Regex("(\\w+)\\W*$")

    fun say(text: String): String {
        if (!text.any { it.isDigit() }) return text
        var t = AM_PM.replace(text) { m -> " " + m.groupValues[1].uppercase() + " M" }
        t = TIME.replace(t) { m -> time(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }
        t = RUPEES.replace(t) { m -> m.groupValues[1] + " rupees" }
        t = RANGE.replace(t, " to ")
        t = THOUSANDS_K.replace(t, "$1 thousand")
        t = LETTER_DIGIT.replace(t, " ")
        t = DIGIT_LETTER.replace(t, " ")
        return NUMBER.replace(t) { m -> word(t, m) }
    }

    private fun word(t: String, m: MatchResult): String {
        val (whole, digits, fraction, suffix, percent) = m.groupValues
        val plain = digits.replace(",", "")
        val n = plain.toLongOrNull() ?: return whole
        val before = LAST_WORD.find(t.substring(0, m.range.first))?.groupValues?.get(1)?.lowercase()
        var out = when {
            suffix in listOf("st", "nd", "rd", "th") && fraction.isEmpty() -> ordinal(n)
            plain.length >= 7 && !digits.contains(',') && fraction.isEmpty() -> plain.map { ONES[it - '0'] }.joinToString(" ")
            plain.length > 1 && plain.startsWith("0") && fraction.isEmpty() -> plain.map { if (it == '0') "oh" else ONES[it - '0'] }.joinToString(" ")
            fraction.isEmpty() && !digits.contains(',') && n in 1100..2099 && (suffix == "s" || before in YEAR_WORDS) -> year(n)
            indianGrouping(digits) -> indian(n)
            else -> cardinal(n)
        }
        if (fraction.isNotEmpty()) out += " point " + fraction.drop(1).map { ONES[it - '0'] }.joinToString(" ")
        if (suffix == "s") out = plural(out)
        if (percent.isNotEmpty()) out += " percent"
        return out
    }

    /** 1,50,000: grouped the Indian way, so read in lakh and crore. */
    private fun indianGrouping(digits: String): Boolean {
        val parts = digits.split(',')
        return parts.size >= 3 && parts.last().length == 3 && parts.drop(1).dropLast(1).all { it.length == 2 }
    }

    fun cardinal(n: Long): String = when {
        n < 20 -> ONES[n.toInt()]
        n < 100 -> TENS[(n / 10).toInt()] + if (n % 10 != 0L) "-" + ONES[(n % 10).toInt()] else ""
        n < 1000 -> ONES[(n / 100).toInt()] + " hundred" + if (n % 100 != 0L) " and " + cardinal(n % 100) else ""
        n < 1_000_000 -> group(n, 1000, "thousand")
        n < 1_000_000_000 -> group(n, 1_000_000, "million")
        else -> group(n, 1_000_000_000, "billion")
    }

    private fun group(n: Long, size: Long, name: String): String {
        val rest = n % size
        return cardinal(n / size) + " " + name + when {
            rest == 0L -> ""
            rest < 100 -> " and " + cardinal(rest)
            else -> " " + cardinal(rest)
        }
    }

    fun indian(n: Long): String {
        if (n < 100_000) return cardinal(n)
        val crore = n / 10_000_000
        val lakh = n % 10_000_000 / 100_000
        val rest = n % 100_000
        return listOfNotNull(
            if (crore > 0) indian(crore) + " crore" else null,
            if (lakh > 0) cardinal(lakh) + " lakh" else null,
            if (rest > 0) cardinal(rest) else null,
        ).joinToString(" ")
    }

    fun year(n: Long): String {
        val hi = n / 100
        val lo = n % 100
        return when {
            n in 2000..2009 -> "two thousand" + if (lo > 0) " and " + ONES[lo.toInt()] else ""
            lo == 0L -> cardinal(hi) + " hundred"
            lo < 10 -> cardinal(hi) + " oh " + ONES[lo.toInt()]
            else -> cardinal(hi) + " " + cardinal(lo)
        }
    }

    fun ordinal(n: Long): String {
        val words = cardinal(n)
        val cut = words.lastIndexOfAny(charArrayOf(' ', '-')) + 1
        val last = words.substring(cut)
        val ord = when {
            last == "one" -> "first"
            last == "two" -> "second"
            last == "three" -> "third"
            last == "five" -> "fifth"
            last == "eight" -> "eighth"
            last == "nine" -> "ninth"
            last == "twelve" -> "twelfth"
            last.endsWith("y") -> last.dropLast(1) + "ieth"
            else -> last + "th"
        }
        return words.substring(0, cut) + ord
    }

    private fun plural(words: String): String = when {
        words.endsWith("y") -> words.dropLast(1) + "ies"
        words.endsWith("x") -> words + "es"
        else -> words + "s"
    }

    private fun time(h: Int, m: Int): String = when {
        m == 0 -> cardinal(h.toLong()) + " o'clock"
        m < 10 -> cardinal(h.toLong()) + " oh " + ONES[m]
        else -> cardinal(h.toLong()) + " " + cardinal(m.toLong())
    }
}
