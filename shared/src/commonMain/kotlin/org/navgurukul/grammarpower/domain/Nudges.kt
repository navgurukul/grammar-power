package org.navgurukul.grammarpower.domain

/** One daily reminder: the notification's title and text. */
data class Nudge(val title: String, val body: String)

/** What a reminder can mention about the learner today. */
data class NudgeFacts(
    /** Current streak in days (0 when it has lapsed). */
    val streak: Int,
    /** Questions the learner got wrong and can try again now. */
    val mistakes: Int,
    /** Title of the next lesson to study, if there is one. */
    val nextLesson: String?,
    /** Lessons finished so far. */
    val lessonsDone: Int,
)

/**
 * The pool of daily reminder messages, and the order they come in.
 *
 * Every message is shown once before any comes back: the pool is shuffled into a fresh order each
 * round, so a learner sees each one about once every five months. A message that names a fact the
 * learner doesn't have yet (a streak, mistakes to fix, a next lesson) is passed over that round.
 *
 * Placeholders: {streak} (needs a streak of 2 or more), {mistakes} such as "1 question" or
 * "3 questions" (needs mistakes to fix), {lesson} (needs a next lesson), {done} (needs 3 or more
 * lessons done). The English is kept simple on purpose: the people reading it are learning English.
 * Many messages are tiny grammar tips themselves; each one must be correct.
 */
object Nudges {
    val pool: List<Nudge> = listOf(
        // Quick and easy
        Nudge("Just 5 minutes", "That's all your grammar needs today. Tap to start."),
        Nudge("Got 5 minutes?", "One short lesson is enough to make your sentences stronger."),
        Nudge("Quick round?", "Shorter than a cup of chai. Let's practise. ☕"),
        Nudge("Tiny habit, big change", "5 minutes of grammar today. Your future self says thank you."),
        Nudge("Before you scroll…", "Give 5 minutes to your English first. Then scroll away!"),
        Nudge("Easy win today", "Open Grammar Power, answer a few questions, done. 🎉"),
        Nudge("Your daily dose", "Of English grammar. No bitter medicine, promise. 😄"),
        Nudge("Less than one song 🎵", "A practice round is shorter than your favourite song."),
        Nudge("Practice o'clock ⏰", "It's grammar time! Just a few minutes."),
        Nudge("Ready, set, grammar!", "Your quick daily practice is ready."),
        Nudge("Metro ride? 🚇", "Two stations are enough for one grammar round."),
        Nudge("Auto stuck in traffic? 🛺", "Perfect time for one quick lesson."),

        // Streaks
        Nudge("🔥 {streak}-day streak!", "Keep the fire burning. Practise today."),
        Nudge("Don't break the chain ⛓️", "You've practised {streak} days in a row. Make it one more!"),
        Nudge("{streak} days strong 💪", "Your streak is waiting for today's practice."),
        Nudge("Protect your streak 🛡️", "{streak} days of hard work. A quick round keeps it safe."),
        Nudge("Streak check 🔥", "{streak} days and counting. Let's add today!"),
        Nudge("Habit unlocked 🔓", "{streak} days of grammar. Keep going today."),
        Nudge("{streak} not out! 🏏", "Your streak innings is {streak} days long. Don't get out today."),
        Nudge("Consistency champion 👑", "{streak} days straight. Today is next!"),
        Nudge("Not today, streak-breaker!", "Save your {streak}-day streak with a quick round. 😄"),
        Nudge("Hyphen tip for your streak", "We say 'a {streak}-day streak' but '{streak} days'. No 's' with the hyphen!"),

        // Mistakes to fix
        Nudge("Fix it, learn it ✅", "Try again: {mistakes} from earlier. Mistakes are the best teachers."),
        Nudge("Second chance 🔁", "Try the {mistakes} you missed again. This time you'll get it right."),
        Nudge("Mistakes = lessons", "You have {mistakes} to try again. Let's turn red into green."),
        Nudge("Quick fix? 🔧", "Just {mistakes} to fix today. You can do it fast."),
        Nudge("Every mistake helps", "{mistakes} waiting for a second try. That's how learning works."),
        Nudge("Red to green 🟢", "Turn {mistakes} from wrong to right today."),
        Nudge("Revenge round 😎", "{mistakes} beat you last time. Not today!"),
        Nudge("Fix-it time 🛠️", "You have {mistakes} to fix. A few minutes is enough."),
        Nudge("Try the tricky ones", "You found {mistakes} hard. Try again today, while you still remember."),
        Nudge("Oops is okay", "Everyone makes mistakes. Fix {mistakes} today and remember the rule better."),
        Nudge("Make, not do", "We 'make' a mistake, not 'do' one. Fix {mistakes} today!"),

        // Next lesson
        Nudge("Next up: {lesson}", "Your next lesson is ready. Tap to start."),
        Nudge("Today's lesson 📖", "'{lesson}' is waiting for you. Just a few minutes."),
        Nudge("Ready for the next one?", "{lesson}: your next step in English grammar. Let's go!"),
        Nudge("New lesson unlocked 🔓", "'{lesson}' is ready. Learn it with your chai. ☕"),
        Nudge("Up next 👉", "{lesson}. A short lesson, a big step."),
        Nudge("Your lesson is ready", "'{lesson}' won't take long. Shall we?"),
        Nudge("Next station 🚉", "Your grammar train has reached '{lesson}'. Hop on!"),
        Nudge("One lesson today?", "Try '{lesson}'. You'll use it in real sentences."),
        Nudge("Curious? 🤔", "Find out what '{lesson}' is about in today's lesson."),
        Nudge("Your next chapter", "'{lesson}' is open. Tap to begin."),

        // Progress
        Nudge("{done} lessons done! 🎉", "Look how far you've come. One more today?"),
        Nudge("You've finished {done} lessons", "That's real progress. Keep going today."),
        Nudge("{done} lessons strong 💪", "Every lesson makes your English stronger."),
        Nudge("Growing every day 🌳", "{done} lessons so far. Let's grow a little more."),
        Nudge("Look at you go! 🚀", "{done} lessons complete. Ready for the next?"),
        Nudge("Keep your {done} lessons", "A quick practice keeps them fresh."),
        Nudge("Runs on the board 🏏", "{done} lessons scored. Add a few more runs today."),
        Nudge("Present perfect, really", "You have finished {done} lessons: done in the past, still true now!"),

        // Grammar fun facts and mini tips
        Nudge("Since or for?", "'Since' is for a starting point: since 2020. 'For' is for a length: for two years."),
        Nudge("A or an?", "It's about sound, not spelling: an hour, an MBA, but a university, a one-day match."),
        Nudge("Less or fewer?", "Fewer for things you can count: fewer cups. Less for things you can't: less chai."),
        Nudge("Its or it's?", "It's = it is. Its = belongs to it: The dog wagged its tail."),
        Nudge("Your or you're?", "You're = you are. Your = belongs to you: You're late for your exam!"),
        Nudge("Their, there, they're", "Their bags are over there. They're on the metro."),
        Nudge("Then or than?", "'Than' compares: taller than me. 'Then' is time: first chai, then work."),
        Nudge("Who's or whose?", "Who's = who is. Whose asks about the owner: Whose bag is this?"),
        Nudge("Lose or loose?", "Lose has one 'o': lose a match. Loose has two: a loose shirt."),
        Nudge("Affect or effect?", "Usually 'affect' is the verb and 'effect' the noun: Rain affects the match."),
        Nudge("Just 'discuss'", "We discuss a topic. No 'about' needed: Let's discuss the plan."),
        Nudge("Return, not 'return back'", "'Return' already means 'go back'. Say: I will return at 5."),
        Nudge("About 'revert'", "Outside India, 'revert' means 'go back to before'. For emails, 'reply' is clearer."),
        Nudge("About 'prepone'", "'Prepone' is Indian English. Elsewhere, say 'bring the meeting forward'."),
        Nudge("Look forward to + -ing", "Say 'I look forward to meeting you', not 'to meet you'."),
        Nudge("After 'did'", "Use the base verb: Did you go? Not 'Did you went?'"),
        Nudge("He, she, it + s", "In the present simple, add -s after he, she, it: She plays cricket on Sundays."),
        Nudge("Doesn't + base verb", "He doesn't like tea. Not 'doesn't likes'. The -s moves to 'does'."),
        Nudge("Every + singular", "Every student has a book. 'Every' takes a singular noun and verb."),
        Nudge("One of the…", "One of my friends is a doctor. Plural noun, singular verb."),
        Nudge("No 'advices'", "Advice can't be counted. Say 'some advice' or 'a piece of advice'."),
        Nudge("No 'informations'", "Information can't be counted. Say 'some information'."),
        Nudge("No 'luggages'", "Luggage can't be counted. Say 'two bags' or 'two pieces of luggage'."),
        Nudge("The news is…", "'News' looks plural but takes 'is': The news is good!"),
        Nudge("Person or people?", "One person, two people. 'Persons' is mostly for legal notices."),
        Nudge("Two hundred, not hundreds", "After a number, keep it singular: two hundred, five thousand, ten lakh."),
        Nudge("Happening right now", "Use -ing for now: I am drinking chai right now."),
        Nudge("'I know', not 'I am knowing'", "Some verbs don't take -ing: know, like, want, need."),
        Nudge("Taller or more tall?", "Short adjectives add -er: taller, faster. Long ones use 'more': more careful."),
        Nudge("No 'more better'", "Use -er or 'more', never both. Say 'better', not 'more better'."),
        Nudge("Good or well?", "Good describes a thing: a good batter. Well describes an action: she bats well."),
        Nudge("At, on, in for time", "At 5 pm, on Monday, in June. Small to big: at, on, in."),
        Nudge("On the metro 🚇", "On the bus, on the train, on the metro. But in a car, in an auto."),
        Nudge("Married to, not with", "She is married to a doctor. Not 'married with'."),
        Nudge("Explain it to me", "Explain something to someone. Not 'explain me'."),
        Nudge("Say or tell?", "Tell someone: tell me the answer. Say something: say hello. Not 'say me'."),
        Nudge("Do or make?", "Make tea, make a plan. Do homework, do the dishes."),
        Nudge("Lend or borrow?", "You borrow from someone. They lend to you: Can I borrow your pen?"),
        Nudge("Cut, cut, cut ✂️", "Some verbs never change: cut, put, hit, let. Today I cut, yesterday I cut."),
        Nudge("Go, went, gone", "Write, wrote, written. Eat, ate, eaten. Irregular verbs love practice!"),
        Nudge("Gone or been?", "She has gone to Pune: she's there now. She has been to Pune: she came back."),
        Nudge("Yesterday? Past simple", "I saw him yesterday. Not 'have seen' with yesterday or last year."),
        Nudge("Two years ago", "'Ago' goes with the past simple: I joined two years ago."),
        Nudge("Will or going to?", "'Going to' for plans: I'm going to apply. 'Will' for quick decisions: I'll pay!"),
        Nudge("If it rains…", "…we will stay home. Not 'If it will rain'. Present after 'if'."),
        Nudge("Used to", "'I used to play cricket' means I played before, but not now."),
        Nudge("Was eating when…", "I was eating when the phone rang. Long action: was eating. Short one: rang."),
        Nudge("Can or could?", "'Could you help me?' sounds softer and more polite than 'Can you help me?'"),
        Nudge("Very or too?", "'Very hot' is just a fact. 'Too hot' is a problem: too hot to drink."),
        Nudge("Not yet!", "Use 'yet' in questions and negatives: Have you eaten yet? Not yet."),
        Nudge("'I agree', not 'I am agree'", "'Agree' is a verb, so it doesn't need 'am'."),
        Nudge("Many or much?", "Many for things you count: many books. Much for things you don't: much water."),
        Nudge("Who or which?", "The girl who won. The bat which broke. 'That' works for both."),
        Nudge("Always a capital I", "Write 'I' as a capital, even mid-sentence: Today I passed!"),
        Nudge("Introduce yourself", "Say 'I am Priya' or 'My name is Priya', not 'Myself Priya'."),
        Nudge("Not always 'isn't it?'", "You're coming, aren't you? She can swim, can't she? Match the tag to the verb."),
        Nudge("The ball was hit", "Active: Riya hit the ball. Passive: The ball was hit by Riya."),
        Nudge("A or the?", "'The' for one we both know: close the door. 'A' for any one: I need a pen."),
        Nudge("Play cricket, not the cricket", "No 'the' before sports and games: We play cricket on Sundays."),
        Nudge("Ravi's bag 🎒", "Ravi's bag = the bag of Ravi. The students' room = a room of many students."),
        Nudge("-ing as a subject", "Swimming is fun. An -ing word can start a sentence as its subject."),
        Nudge("Fun fact: 'Go.'", "'Go.' is a full sentence! In commands, the subject 'you' is hidden."),
        Nudge("Fun fact: A to Z 🦊", "'The quick brown fox jumps over the lazy dog' uses every letter A to Z."),
        Nudge("Fun fact: the letter E", "E is the most common letter in English. Count them in this message!"),
        Nudge("Fun fact: desi words 🇮🇳", "'Shampoo', 'jungle' and 'pyjamas' came into English from Indian languages."),
        Nudge("Fun fact: bungalow 🏡", "'Bungalow' comes from 'bangla', meaning 'of Bengal'."),

        // Exams and jobs
        Nudge("Interview tip 💼", "Say 'I have three years of experience', not 'I am having experience'."),
        Nudge("Interview ready?", "Good grammar makes a good first impression. One lesson today."),
        Nudge("Exam season? 📝", "Grammar questions are easy marks. Practise a few now."),
        Nudge("Your CV speaks first", "Clean grammar on a CV gets noticed. Practise 5 minutes today."),
        Nudge("CV tip 📄", "Past tense for old jobs: 'Managed a team'. Present for your job now: 'Manage a team'."),
        Nudge("Email tip ✉️", "'I am writing to ask about…' is a clear, polite way to start a formal email."),
        Nudge("Tell me about yourself", "Start with 'I am…' and use full sentences. Practise them today."),
        Nudge("Spot the error 🔍", "Exams love subject-verb errors: 'He go' should be 'He goes'. Practise today."),
        Nudge("Bank exam? SSC? 🏦", "Grammar is in every English paper. 5 minutes a day adds up."),
        Nudge("Applying for a job?", "'I am applying for the post of…' sounds clear and correct."),
        Nudge("Group discussion tip 🗣️", "'In my opinion…' and 'I think…' are clear ways to share your view."),
        Nudge("Board exams 📚", "Tenses, articles, prepositions: small rules, big marks. Practise today."),
        Nudge("Customer call tip ☎️", "'May I know your name, please?' is polite and correct."),

        // Motivation
        Nudge("You're getting better", "Every day you practise, your sentences grow stronger."),
        Nudge("Proud of you", "Learning grammar in a new language is brave. Keep it going today."),
        Nudge("You can do this 💪", "One short lesson. You've got this."),
        Nudge("Mistakes are allowed", "Every fluent speaker made thousands of mistakes first. Keep practising."),
        Nudge("Every expert started here", "With one rule at a time. Your turn today."),
        Nudge("Your dream needs English", "Job, studies, travel: good English opens doors. 🚪"),
        Nudge("Confidence is built daily", "Each rule you know makes speaking easier."),
        Nudge("Big goals, small steps", "Today's step is a short grammar lesson."),
        Nudge("You started for a reason", "Remember why? Let's take one more step today."),
        Nudge("Champion mindset 🏆", "Champions practise even on ordinary days. Like today."),
        Nudge("Daily riyaz 🎶", "Musicians practise every day. Grammar needs riyaz too."),
        Nudge("Brick by brick 🧱", "Every rule builds your English house. Add one today."),
        Nudge("Speak without fear", "Grammar is a tool, not a test. Practise, then talk freely."),

        // Fun and everyday life
        Nudge("Chai and grammar ☕", "Sip your chai and fix a few sentences."),
        Nudge("Cricket tip 🏏", "Nets practice wins matches. Grammar practice wins conversations."),
        Nudge("Lunch break? 🍛", "A quick lesson with your lunch. Tasty and smart."),
        Nudge("Your English tiffin 🍱", "Packed and ready. Open it for a quick practice."),
        Nudge("Bollywood moment 🎬", "Every hero rehearses before the big scene. So can you."),
        Nudge("Knock knock 🚪", "Who's there? Your grammar lesson. Let it in!"),
        Nudge("Breaking news 📰", "Local learner fixes tenses in 5 minutes. Could be you!"),
        Nudge("Pop quiz! ✏️", "Don't worry, it's a friendly one. Tap to start."),
        Nudge("Grammar Power, activate! ⚡", "Your daily power-up is ready."),
        Nudge("Challenge accepted?", "Can you get every answer right today? 🎯"),
        Nudge("Before the next reel…", "One quick grammar round. Then enjoy!"),
    )

    /** The order of the pool in round [round]: every index once, shuffled the same way each time. */
    fun order(round: Int, size: Int = pool.size): IntArray {
        val a = IntArray(size) { it }
        val r = JavaRandom(round * 7919L + 17)
        for (i in size - 1 downTo 1) { val j = r.nextInt(i + 1); val t = a[i]; a[i] = a[j]; a[j] = t }
        return a
    }

    /** Whether [n] can be shown with [f]: every fact it names is there. */
    fun usable(n: Nudge, f: NudgeFacts): Boolean {
        val t = n.title + n.body
        return ("{streak}" !in t || f.streak >= 2) &&
            ("{mistakes}" !in t || f.mistakes > 0) &&
            ("{lesson}" !in t || !f.nextLesson.isNullOrBlank()) &&
            ("{done}" !in t || f.lessonsDone >= 3)
    }

    /** [n] with its placeholders replaced by the facts in [f]. */
    fun fill(n: Nudge, f: NudgeFacts): Nudge {
        fun s(x: String) = x
            .replace("{streak}", f.streak.toString())
            .replace("{mistakes}", if (f.mistakes == 1) "1 question" else "${f.mistakes} questions")
            .replace("{lesson}", f.nextLesson.orEmpty().trim())
            .replace("{done}", f.lessonsDone.toString())
        return Nudge(s(n.title), s(n.body))
    }

    /**
     * The message at position [pos] in the endless sequence of rounds, skipping messages that
     * don't fit [f]. Returns it and the position to start from next time.
     */
    fun pick(pos: Int, f: NudgeFacts): Pair<Nudge, Int> {
        val size = pool.size
        var p = maxOf(0, pos)
        repeat(size * 2) {
            val round = p / size
            val i = order(round)[p % size]
            // Don't show the same message twice in a row across the join between two rounds.
            val repeatAtJoin = p % size == 0 && round > 0 && order(round - 1)[size - 1] == i
            p++
            if (!repeatAtJoin && usable(pool[i], f)) return fill(pool[i], f) to p
        }
        return pool[0] to p // unreachable: the pool has plenty of messages that need no facts
    }
}

/**
 * java.util.Random's generator, written out so the reminder order stays exactly as it was before the code became
 * multiplatform: the position saved on each phone keeps pointing at the same place in the rotation.
 */
internal class JavaRandom(seed: Long) {
    private var seed = (seed xor MULTIPLIER) and MASK

    private fun next(bits: Int): Int {
        seed = (seed * MULTIPLIER + 0xBL) and MASK
        return (seed ushr (48 - bits)).toInt()
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0)
        var r = next(31)
        val m = bound - 1
        if ((bound and m) == 0) return ((bound.toLong() * r.toLong()) shr 31).toInt()
        var u = r
        while (true) {
            r = u % bound
            if (u - r + m >= 0) return r
            u = next(31)
        }
    }

    private companion object {
        const val MULTIPLIER = 0x5DEECE66DL
        const val MASK = (1L shl 48) - 1
    }
}
