package org.navgurukul.grammarpower

/** Who reads sentences aloud on Android: NavGurukul's own voice (the default), or the phone's Indian or British one. */
enum class VoicePick { NAVGURUKUL, INDIAN, BRITISH }

/** Where NavGurukul's own voice is on this phone. */
enum class OwnVoice {
    /** Ready to read. */
    READY,

    /** Still coming from Play, just after install or an update: the phone's voice reads until then. */
    DOWNLOADING,

    /** Not on this phone (not installed from Play, or it can't run here): the phone's voice reads. */
    MISSING,
}

/**
 * A voice with a choice: Android's. Settings shows the choice only when [Host.voice] is one (the Windows and web
 * voices aren't). Kept apart from [Voice] so the other platforms don't change.
 *
 * The default is NavGurukul's own voice. A learner who picked Indian or British English before keeps that pick.
 */
interface AccentVoice {
    var pick: VoicePick

    /** Where NavGurukul's own voice is. Cheap: Settings asks every few seconds. */
    fun ownVoice(): OwnVoice

    /** The device has an Indian English voice ready to read with. */
    fun hasIndian(): Boolean

    /** Opens the device's own screen for downloading voices. */
    fun getIndian()
}
