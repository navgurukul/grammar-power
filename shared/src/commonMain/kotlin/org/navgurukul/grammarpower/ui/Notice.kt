package org.navgurukul.grammarpower.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.domain.Share

/** A short message in an Ella pill, such as "Copied" after sharing on a computer. Not a toast. */
class Notice {
    var text by mutableStateOf<String?>(null)
        private set
    var shown by mutableIntStateOf(0)
        private set

    fun show(message: String) { text = message; shown++ }
    fun hide() { text = null }
}

val LocalNotice = staticCompositionLocalOf { Notice() }

/** Shares [Share]: the share sheet on a phone; on a computer the text is copied and the screen says "Copied". */
@Composable
fun rememberShare(): (Share) -> Unit {
    val host = LocalHost.current
    val notice = LocalNotice.current
    return remember(host, notice) { { s -> if (host.share(s) && host.shareCopies) notice.show("Copied") } }
}

/** The [Notice] pill: ink with white words, for a moment. */
@Composable
fun NoticePill(notice: Notice, modifier: Modifier = Modifier) {
    LaunchedEffect(notice.shown) { if (notice.text != null) { delay(1600); notice.hide() } }
    AnimatedVisibility(notice.text != null, modifier, enter = fadeIn(tween(150)), exit = fadeOut(tween(250))) {
        Txt(
            notice.text.orEmpty(), sans(15.sp, FontWeight.Bold),
            Modifier.clip(CircleShape).background(Ella.ink).padding(horizontal = 20.dp, vertical = 11.dp).testTag("notice"),
            color = Ella.white,
        )
    }
}
