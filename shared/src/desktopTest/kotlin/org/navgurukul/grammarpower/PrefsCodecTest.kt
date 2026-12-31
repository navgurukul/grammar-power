package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The web app's progress, as the text it keeps in localStorage. */
class PrefsCodecTest {
    @Test fun everyKindOfValueComesBackTheSame() {
        val m = mapOf<String, Any>(
            "streak" to 12, "reminder" to false, "lang" to "hi",
            "done" to setOf("l1", "l2"), "none" to emptySet<String>(),
            "tricky\tkey\nwith\\slash" to "line one\nline\ttwo \\ end",
        )
        assertEquals(m, PrefsCodec.decode(PrefsCodec.encode(m)))
    }

    @Test fun nothingSavedYetIsEmpty() {
        assertTrue(PrefsCodec.decode(null).isEmpty())
        assertTrue(PrefsCodec.decode("").isEmpty())
    }

    @Test fun damagedLinesAreSkippedAndTheRestKept() {
        val text = PrefsCodec.encode(mapOf("a" to 1)) + "\nnot a line\ni\tb\tnot-a-number\n" + PrefsCodec.encode(mapOf("c" to "x"))
        assertEquals(mapOf<String, Any>("a" to 1, "c" to "x"), PrefsCodec.decode(text))
    }
}
