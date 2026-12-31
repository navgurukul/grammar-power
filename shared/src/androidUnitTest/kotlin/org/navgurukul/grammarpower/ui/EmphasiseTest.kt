package org.navgurukul.grammarpower.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class EmphasiseTest {
    private fun shown(text: String) = emphasise(text, Color.Red).let { s -> s.text to s.spanStyles.map { s.text.substring(it.start, it.end) } }

    @Test fun quotedWordsLoseTheirMarksAndAreHighlighted() {
        assertEquals("These sound softer than Can you." to listOf("Can you"), shown("These sound softer than 'Can you'."))
        assertEquals(listOf("please", "a bit"), shown("Words like 'please' and 'a bit' help.").second)
    }

    @Test fun apostrophesInsideWordsAreNotQuotes() {
        assertEquals(listOf("I'm afraid I can't", "Sure"), shown("Say 'I'm afraid I can't' or 'Sure'.").second)
        assertEquals(emptyList<String>(), shown("Don't say it, it's rude.").second)
    }

    @Test fun shortFormsLikeApostropheDAreNotQuotes() {
        assertEquals(listOf("had"), shown("In I'd better, 'd is short for 'had'.").second)
        assertEquals(listOf("had better"), shown("What does 'd stand for? It stands for 'had better'.").second)
    }

    @Test fun worksInHindiText() {
        assertEquals(listOf("goes"), shown("he, she, it के साथ 'goes' लगता है।").second)
    }
}
