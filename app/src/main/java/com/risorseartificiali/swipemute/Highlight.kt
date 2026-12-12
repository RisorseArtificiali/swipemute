package com.risorseartificiali.swipemute

import android.media.AudioManager
import com.risorseartificiali.swipemute.MuteCoordinator.Outcome
import com.risorseartificiali.swipemute.MuteCoordinator.Result

/** The event log's lines, in one place so the screen can read them back. */
object LogLine {
    private const val MODE = "mode"
    private const val MIC = "mic"
    private const val RELEASED = "released"
    private const val LATER = "later"
    private const val PENDING = "pending="
    private const val SERVICE = "service"
    private const val REFUSED = "refused:"
    private const val TAP = "tap"

    enum class Service(val word: String) { STARTED("started"), RESTARTED("restarted"), STOPPED("stopped") }

    fun mode(time: String, mode: Int) = "$time $MODE $mode"
    fun gesture(time: String, gesture: Gesture) = "$time gesture $gesture"
    /** A volume change from the phone's own key, which reads like a swipe and is not acted on. */
    fun phoneKey(time: String, gesture: Gesture, key: String? = null) = gesture(time, gesture) + " ignored phone key" + key?.let { " $it" }.orEmpty()
    /** A volume change while the call's audio is not on earbuds: no swipe can have made it. */
    fun notEarbuds(time: String, gesture: Gesture) = gesture(time, gesture) + " ignored, call audio not on earbuds"
    /** [phone] goes before the source word, which readers expect last. */
    fun command(time: String, command: Command, source: Source, phone: PhoneState? = null) =
        "$time command $command" + phone?.let { " $it" }.orEmpty() + suffix(source)
    /** The vibration a swipe's outcome gets, so the log tells what the user felt. */
    fun feedback(time: String, feedback: Feedback, vibrated: Boolean) = "$time feedback $feedback vibrated=$vibrated"
    /** A notice posted or cleared, and whether the app vibrated for it. */
    fun notice(time: String, kind: Notice.Kind, vibrated: Boolean) = "$time notice $kind vibrated=$vibrated"
    fun noticeCleared(time: String) = "$time notice cleared"

    enum class Screen(val word: String) { OFF("off"), ON("on"), UNLOCKED("unlocked") }

    /** The screen turning off, on, or unlocked during a call: when the meeting's button left or came back in reach. */
    fun screen(time: String, state: Screen) = "$time screen ${state.word}"
    /** The accessibility service bound or dropped by Android, which takes the meeting's button out of reach. */
    fun accessibility(time: String, connected: Boolean) = "$time accessibility ${if (connected) "connected" else "disconnected"}"
    fun waitingForConsent(time: String) = "$time accessibility waiting for consent"
    fun mic(time: String, outcome: Outcome, source: Source = Source.SWIPE) = "$time $MIC ${outcome.result}" + details(outcome) + suffix(source)
    fun micChanged(time: String, muted: Boolean) = "$time $MIC changed muted=$muted"
    fun released(time: String, outcome: Outcome) = lift(time, RELEASED, outcome)
    fun liftedLater(time: String, outcome: Outcome) = lift(time, LATER, outcome)
    fun service(time: String, state: Service) = "$time $SERVICE ${state.word}"
    fun refused(time: String, reason: String) = "$time $SERVICE $REFUSED $reason"
    fun claimsNotSaved(time: String) = "$time claims not saved"
    fun bubbleRefused(time: String, reason: String) = "$time bubble $REFUSED $reason"
    fun muteError(time: String, error: String) = "$time mute error $error"
    fun exportFailed(time: String, error: String) = "$time export failed $error"
    /** The screen woken for a press on [pkg]'s button with the phone locked: whether the button showed up, and when. */
    fun wake(time: String, pkg: String, ready: Boolean, millis: Long) = "$time wake $pkg ready=$ready ms=$millis"
    /** The screen woken for a press could not be turned off again: the accessibility service went away or refused. */
    fun wakeNotUndone(time: String) = "$time wake screen left on"
    /** How many times the meeting's window was searched during the call that just ended. */
    fun buttonSearches(time: String, count: Int) = "$time button searches $count"

    /** The rule the service and the screen share: only an internet call counts, not a ringtone or a phone call. */
    fun isCall(mode: Int) = mode == AudioManager.MODE_IN_COMMUNICATION

    // A mute lifted without a command: at call end (released) or when a waiting unmute could happen (later).
    private fun lift(time: String, word: String, outcome: Outcome) = "$time $MIC $word ${outcome.result}" + details(outcome)

    /** The action that acted and the mutes left out of reach, after the result so older readers still parse it. */
    private fun details(outcome: Outcome) = (if (outcome.acted.isEmpty()) "" else " " + outcome.acted.joinToString(",")) +
        if (outcome.pending.isEmpty()) "" else " $PENDING" + outcome.pending.joinToString(",")

    // The inverses of details(): the word after the result holds the acted list, a tagged one the pending list.
    private fun actedOf(words: List<String>): List<String> {
        val acted = words.getOrNull(if (words[2] == RELEASED || words[2] == LATER) 4 else 3) ?: return emptyList()
        return if (acted.startsWith(PENDING) || acted == TAP) emptyList() else acted.split(',')
    }

    private fun hasPending(words: List<String>) = words.any { it.startsWith(PENDING) }

    // Swipe lines carry no word, so logs written before the bubble read as swipes.
    private fun suffix(source: Source) = if (source == Source.TAP) " $TAP" else ""

    /** Who asked for a mute change; only mic and command lines carry it. */
    fun sourceOf(words: List<String>) = if (words.last() == TAP) Source.TAP else Source.SWIPE

    /** True when the meeting's own button did the work: the others in the meeting see the mute change. */
    fun viaButton(words: List<String>) = words[1] == MIC && actedOf(words).any { it.startsWith(ButtonMuteAction.PREFIX) }

    fun isService(words: List<String>) = words[1] == SERVICE

    /** The audio mode of a mode line, null for any other line. */
    fun modeOf(words: List<String>): Int? = if (words[1] == MODE) words[2].toIntOrNull() else null

    /** The highlight of a mic or service line, null for any other line. */
    fun eventOf(words: List<String>): Highlight? {
        fun result(i: Int) = Result.entries.find { it.name == words.getOrNull(i) }
        fun lift(done: Highlight) = when (result(3)) {
            Result.UNMUTED -> done
            Result.FAILED -> Highlight.LIFT_FAILED
            else -> null
        }
        return when (words[1]) {
            MIC -> when {
                words[2] == RELEASED -> lift(Highlight.MUTE_LIFTED)
                words[2] == LATER -> lift(Highlight.UNMUTED_LATER)
                // A refused unmute comes first: opening the meeting would not fix it.
                result(2) == Result.FAILED -> Highlight.FAILED
                // The user asked to unmute, but a mute in the meeting could not be reached and is still on.
                hasPending(words) -> Highlight.STILL_MUTED
                else -> when (result(2)) {
                    Result.MUTED -> Highlight.MUTED
                    Result.UNMUTED -> Highlight.UNMUTED
                    else -> null
                }
            }
            SERVICE -> when (words[2]) {
                REFUSED -> Highlight.LISTENING_REFUSED
                Service.STOPPED.word -> Highlight.LISTENING_STOPPED
                Service.STARTED.word, Service.RESTARTED.word -> Highlight.LISTENING_STARTED
                else -> null
            }
            else -> null
        }
    }
}

/** Where a mute change came from: an earbud swipe or a tap on the bubble. */
enum class Source { SWIPE, TAP }

/** What the event log means to a user; volume and broadcast lines have no highlight and stay in the raw view. */
enum class Highlight {
    CALL_STARTED, CALL_ENDED, MUTED, UNMUTED, FAILED, MUTE_LIFTED, LIFT_FAILED, STILL_MUTED, UNMUTED_LATER,
    LISTENING_STARTED, LISTENING_STOPPED, LISTENING_REFUSED;

    data class Entry(val time: String, val highlight: Highlight, val source: Source = Source.SWIPE, val viaButton: Boolean = false)

    companion object {
        /** Reads log lines oldest first, as the log stores them. */
        fun fromLog(lines: List<String>): List<Entry> {
            var inCall = false
            return lines.mapNotNull { line ->
                val words = line.split(' ')
                if (words.size < 3) return@mapNotNull null
                // A listening session starts outside a call; the mode line that follows says otherwise.
                if (LogLine.isService(words)) inCall = false
                val highlight = LogLine.modeOf(words)?.let { mode ->
                    val wasInCall = inCall
                    inCall = LogLine.isCall(mode)
                    when {
                        inCall && !wasInCall -> CALL_STARTED
                        wasInCall && !inCall -> CALL_ENDED
                        else -> null
                    }
                } ?: LogLine.eventOf(words)
                highlight?.let { Entry(words[0].substringBefore('.'), it, LogLine.sourceOf(words), LogLine.viaButton(words)) }
            }
        }
    }
}
