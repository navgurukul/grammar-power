package org.navgurukul.grammarpower.voice

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What NavGurukul's voice is given to read: its training clean-up (all the voice pack's vectors) and the app's own. */
class SpeechTextTest {
    @Test fun textStepPassesEveryVectorOfTheVoicePack() {
        val json = javaClass.classLoader!!.getResourceAsStream("text_step_vectors.json")!!.reader(Charsets.UTF_8).readText()
        val vectors = JSONArray(json)
        assertEquals(20, vectors.length())
        val wrong = (0 until vectors.length()).map { vectors.getJSONObject(it) }
            .filter { SpeechText.textStep(it.getString("typed")) != it.getString("cleaned") }
            .map { "${it.getString("typed")} -> ${SpeechText.textStep(it.getString("typed"))} (want ${it.getString("cleaned")})" }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun textStepExtraEnglishCases() {
        // TEXT_STEP.md, "Extra cases for English", checked against the original function.
        mapOf(
            "plan" to "plan.",
            "What is your plan for Sunday" to "What is your plan for Sunday.",
            "I can\u2019t untie this knot" to "I can't untie this knot.",
            "great-grandmother -" to "great-grandmother.",
            "A \"quoted\" (word)..." to "A quoted word.",
            "Wait... what?" to "Wait, what?",
            "What is your {plan} for Sunday?" to "What is your plan for Sunday?",
        ).forEach { (typed, cleaned) -> assertEquals(typed, cleaned, SpeechText.textStep(typed)) }
    }

    private fun say(s: String) = SpeechText.forVoice(s)

    @Test fun everyLineEndsWithAMark() {
        assertEquals("Riya sings beautifully.", say("Riya sings beautifully"))
        assertEquals("Are your parents at home?", say("Are your parents at home?"))
        assertEquals("plan.", say("plan"))
    }

    @Test fun quotedWordsLoseTheirQuoteMarksButKeepApostrophes() {
        assertEquals("Use tell with a person: tell me.", say("Use 'tell' with a person: 'tell me'."))
        assertEquals("Use tell with a person.", say("Use \u2018tell\u2019 with a person."))
        assertEquals("It's raining again.", say("It\u2019s raining again."))
        assertEquals("You're late again!", say("You're late again!"))
        assertEquals("She said hello to me.", say("She said \u201Chello\u201D to me."))
        assertEquals("Could you change my seat? I'm afraid I can't. The train is full.", say("\"Could you change my seat?\" \"I'm afraid I can't. The train is full.\""))
        assertEquals("The students books are here.", say("The students' books are here."))
        assertEquals("It is six o'clock.", say("It is 6:00."))
    }

    @Test fun blanksAreReadAsBlank() {
        assertEquals("Imran made hot chai for blank this morning.", say("Imran made hot chai for ___ this morning."))
    }

    @Test fun emojiAndSymbolsGo() {
        assertEquals("Well done!", say("Well done! \uD83C\uDF89"))
        assertEquals("Thumbs up.", say("Thumbs up \uD83D\uDC4D\uD83C\uDFFD"))
        assertEquals("Tea and biscuits.", say("Tea & biscuits"))
        assertEquals("Who is your favourite cricketer? Virat Kohli.", say("Who is your favourite cricketer? \u2014 Virat Kohli."))
        assertEquals("Wait, I am coming.", say("Wait \u2014 I am coming."))
        assertEquals("We called her last night.", say("\u2192 We called her last night."))
        assertEquals("He or she is here.", say("He / she is here."))
        assertEquals("Lie means rest: Nani lay down.", say("Lie = rest: Nani lay down."))
    }

    @Test fun numbersBecomeEnglishWords() {
        assertEquals("There are two guards at the bank.", say("There are 2 guards at the bank."))
        assertEquals("I have lived in Pune since twenty nineteen.", say("I have lived in Pune since 2019."))
        assertEquals("Gopal's father built this house in nineteen ninety-five.", say("Gopal's father built this house in 1995."))
        assertEquals("I graduated in two thousand and nine.", say("I graduated in 2009."))
        assertEquals("Cricket practice starts at six A M.", say("Cricket practice starts at 6 a.m."))
        assertEquals("The shop is open until nine P M.", say("The shop is open until 9 p.m."))
        assertEquals("Vikram set another alarm for five ten.", say("Vikram set another alarm for 5:10."))
        assertEquals("When does the train leave? At six thirty.", say("When does the train leave? \u2014 At 6:30."))
        assertEquals("This phone cost me fifteen thousand rupees.", say("This phone cost me 15,000 rupees."))
        assertEquals("The bag costs five hundred rupees.", say("The bag costs \u20B9500."))
        assertEquals("The car costs one lakh fifty thousand rupees.", say("The car costs \u20B91,50,000."))
        assertEquals("Unless you attend seventy-five percent of the classes, you can't sit for the exam.", say("Unless you attend 75% of the classes, you can't sit for the exam."))
        assertEquals("Tanvi chose science after Class ten.", say("Tanvi chose science after Class 10."))
        assertEquals("Asha took a thirty-day yoga challenge.", say("Asha took a 30-day yoga challenge."))
        assertEquals("Chandrayaan-three's landing was a historic moment.", say("Chandrayaan-3's landing was a historic moment."))
        assertEquals("She came first in the twenty-first race.", say("She came first in the 21st race."))
        assertEquals("Water boils at one hundred degrees Celsius.", say("Water boils at 100\u00B0C."))
        assertEquals("Read pages five to ten.", say("Read pages 5-10."))
        assertEquals("Music changed in the nineteen nineties.", say("Music changed in the 1990s."))
        assertEquals("He watched the T twenty final.", say("He watched the T20 final."))
        assertEquals("It weighs two point five kilos.", say("It weighs 2.5 kilos."))
        assertEquals("One hundred and one guests came.", say("101 guests came.").replaceFirstChar { it.uppercase() })
    }

    @Test fun hindiInDevanagariKeepsItsDigitsAndMarks() {
        assertEquals("मेरे पास 2 किताबें हैं.", say("मेरे पास 2 किताबें हैं।"))
    }

    @Test fun numberWords() {
        assertEquals("one thousand two hundred and thirty-four", Numbers.cardinal(1234))
        assertEquals("one million and five", Numbers.cardinal(1_000_005))
        assertEquals("two crore fifty lakh", Numbers.indian(25_000_000))
        assertEquals("nineteen hundred", Numbers.year(1900))
        assertEquals("nineteen oh five", Numbers.year(1905))
        assertEquals("twelfth", Numbers.ordinal(12))
        assertEquals("ninety-ninth", Numbers.ordinal(99))
        assertEquals("twentieth", Numbers.ordinal(20))
    }

    @Test fun wordsCountsLoneWords() {
        assertEquals(1, SpeechText.words("plan"))
        assertEquals(1, SpeechText.words("It's"))
        assertEquals(3, SpeechText.words("Please sit here."))
        assertTrue(SpeechText.words("Riya sings beautifully.") > 2)
        assertFalse(SpeechText.words("advice") > 2)
    }
}
