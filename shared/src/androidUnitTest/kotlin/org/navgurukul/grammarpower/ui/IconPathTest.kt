package org.navgurukul.grammarpower.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class IconPathTest {
    @Test fun compactArcFlagsAreWrittenOut() {
        assertEquals("M 13.4 7.5 a 2.6 2.6 0 1 0 5.2 0 a 2.6 2.6 0 1 0 -5.2 0", expandArcFlags("M13.4 7.5a2.6 2.6 0 105.2 0a2.6 2.6 0 10-5.2 0"))
    }

    @Test fun otherCommandsKeepTheirNumbers() {
        assertEquals("M 15 5 l -7 7 7 7", expandArcFlags("M15 5l-7 7 7 7"))
        assertEquals("M 2.5 6.3 c 0 -1 .8 -1.8 1.8 -1.7 z", expandArcFlags("M2.5 6.3c0-1 .8-1.8 1.8-1.7z"))
    }

    @Test fun repeatedArcsCountTheirFlagsAgain() {
        assertEquals("A 1 1 0 0 1 2 2 1 1 0 1 0 3 3", expandArcFlags("A1 1 0 012 2 1 1 0 103 3"))
    }
}
