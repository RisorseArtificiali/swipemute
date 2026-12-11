package app.swipemute

import android.content.Context

/** A meeting app's own microphone button: where to find it and how its label tells the state. */
data class MeetingApp(
    val packageName: String,
    val viewId: String,
    val mutedLabels: Set<String>,
    val unmutedLabels: Set<String>,
) {
    /** True when the label says the meeting is muted, null when the label is not one we know. */
    fun mutedFrom(label: String?) = when (label) {
        in mutedLabels -> true
        in unmutedLabels -> false
        else -> null
    }
}

object MeetingApps {
    /**
     * Reads the data file: so an update of Meet or Teams is fixed without touching the code. A line without
     * exactly four fields is skipped, so a bad edit loses that app, not the whole listening service.
     */
    fun parse(text: String): List<MeetingApp> = text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val fields = line.split('|').map { it.trim() }
            if (fields.size != 4) return@mapNotNull null
            val (pkg, id, muted, unmuted) = fields
            MeetingApp(pkg, id, labels(muted), labels(unmuted))
        }

    private fun labels(field: String) = field.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun load(context: Context) = parse(context.resources.openRawResource(R.raw.meeting_apps).bufferedReader().use { it.readText() })
}

/** The meeting's mute control as found right now: its label then, and how to press it, true when the press went out. */
class MeetingButton(val description: String?, val click: () -> Boolean)

/** Finds the meeting's mute control; separate from the action so the action runs on the JVM with a fake. */
fun interface ButtonFinder {
    /** Null when the control cannot be reached now: access off, screen off for the button, or not shown. */
    fun find(app: MeetingApp): MeetingButton?
}

/** This finder's control, else [other]'s; a press this one cannot deliver goes to [other]'s control instead. */
fun ButtonFinder.orElse(other: ButtonFinder) = ButtonFinder { app ->
    val button = find(app) ?: return@ButtonFinder other.find(app)
    MeetingButton(button.description) { button.click() || other.find(app)?.click() == true }
}

/**
 * Mutes by pressing one meeting app's own mute control, so the meeting shows the mute to everyone: the action of its
 * call notification, which works with the screen off, or its button, which needs the meeting on screen (over the lock
 * screen counts). Only with a label it knows; otherwise the next action is used.
 * One action per app, so a mute set in one meeting is never lifted by pressing another meeting's button.
 */
class ButtonMuteAction(
    val app: MeetingApp,
    private val finder: ButtonFinder,
    private val waitMillis: Long = 50,
) : MuteAction {
    override val id = PREFIX + app.packageName

    // The mute lives in the meeting: when the meeting ends, so does the mute.
    override val outlivesCall = false

    // Only a button whose label is known: an unknown one (another language, a new version) is out of reach.
    private fun locate(): MeetingButton? = finder.find(app)?.takeIf { app.mutedFrom(it.description) != null }

    override fun read() = locate()?.let { app.mutedFrom(it.description) }

    override fun setMuted(muted: Boolean) {
        val button = locate() ?: return
        if (app.mutedFrom(button.description) == muted) return
        button.click()
        // The app updates the label after the click: wait for it, so the coordinator's read-back sees the result.
        repeat(POLLS) {
            if (read() == muted) return
            Thread.sleep(waitMillis)
        }
    }

    companion object {
        /** Claims are written to disk as this prefix and the package: never rename. */
        const val PREFIX = "button:"
        private const val POLLS = 10

        /** One action per meeting app, in the data file's order. */
        fun forApps(apps: List<MeetingApp>, finder: ButtonFinder, waitMillis: Long = 50) =
            apps.map { ButtonMuteAction(it, finder, waitMillis) }
    }
}
