package app.bharosa.core.entry

import app.bharosa.core.access.Box
import app.bharosa.core.access.Guard
import app.bharosa.core.access.Node
import app.bharosa.core.access.Screen
import app.bharosa.core.access.WindowKind
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.flow.Words

/**
 * The screen the side key was pressed on, as Android's assistant hands it
 * over (one view tree per window). The app copies each view into an
 * [AssistNode]; this turns them into the same [Screen] the accessibility
 * service makes, so the scam check reads both the same way: visible labels
 * only, never typed text, nothing at all from a screen with a password or PIN
 * box ([ScamCheck.textOf]). Nothing leaves the phone.
 */
data class AssistNode(
    val text: String = "",
    val desc: String = "",
    val className: String = "",
    /** android.text.InputType, 0 when the view takes no input. */
    val inputType: Int = 0,
    /** View.VISIBLE is 0; INVISIBLE and GONE hide the view and everything under it. */
    val visibility: Int = 0,
    /** Index of the parent in the list, -1 for a window's root. */
    val parent: Int = -1,
    /** Android withheld this view from the assistant (FLAG_SECURE or the app asked). */
    val blocked: Boolean = false,
)

/** What the assistant read: the app's package, its words for the checks, and whether it was a private screen. */
data class ScreenRead(
    val pkg: String,
    val text: String?,
    val privateScreen: Boolean,
    /**
     * A picture of the screen may be kept: false on a private screen, and on one
     * that shows an OTP, PIN, card or password label (core Guard), like the
     * accessibility path, whose words are still read for the scam check.
     */
    val pictureOk: Boolean = !privateScreen,
)

object AssistScreen {
    /** A view tree this deep is cut off (assist trees are a few hundred views). */
    const val MAX_NODES = 4000

    private val EDIT_CLASSES = listOf("EditText", "AutoCompleteTextView", "TextInputEditText", "SearchView\$SearchAutoComplete")

    /** True when a view is hidden by itself or by any view above it. */
    private fun hidden(nodes: List<AssistNode>, i: Int): Boolean {
        var k = i
        var hops = 0
        while (k >= 0 && k < nodes.size && hops < 256) {
            if (nodes[k].visibility != 0) return true
            k = nodes[k].parent; hops++
        }
        return false
    }

    fun toScreen(pkg: String, nodes: List<AssistNode>): Screen = Screen(
        pkg = pkg,
        window = WindowKind.APP,
        locked = false,
        screenOn = true,
        nodes = nodes.take(MAX_NODES).mapIndexed { i, n ->
            val editable = n.inputType != 0 || EDIT_CLASSES.any { n.className.endsWith(it) }
            Node(
                text = n.text, desc = n.desc, className = n.className,
                visible = !hidden(nodes, i),
                password = Guard.sensitiveInput(n.inputType),
                inputType = n.inputType,
                editable = editable,
                box = Box(0, 0, 1, 1),
                parent = n.parent,
            )
        },
    )

    /**
     * The words on the screen for the scam check, or a private screen when it
     * shows a password or PIN box, or when Android withheld part of it.
     */
    fun read(pkg: String, nodes: List<AssistNode>): ScreenRead {
        if (nodes.any { it.blocked }) return ScreenRead(pkg, null, privateScreen = true)
        val screen = toScreen(pkg, nodes)
        val private = screen.nodes.any { it.visible && it.password }
        val text = if (private) null else ScamCheck.textOf(screen)
        val shows = screen.nodes.any { it.visible && Guard.private(it.label) }
        return ScreenRead(pkg, text, privateScreen = private, pictureOk = !private && !shows)
    }
}

/**
 * "Is this made by AI?" asked over a screen: some apps print a label on the
 * post itself ("Made with AI", "AI info", "AI-generated"). This looks for
 * those words among the screen's labels. A label is strong evidence; no label
 * proves nothing, and Bharosa says so. Pixels are never judged (core/check/AiCheck).
 */
object ScreenAi {
    private val LABELS = listOf(
        Regex("\\bmade with ai\\b", RegexOption.IGNORE_CASE),
        Regex("\\bai info\\b", RegexOption.IGNORE_CASE),
        Regex("\\bai[- ]generated\\b", RegexOption.IGNORE_CASE),
        Regex("\\bgenerated (with|by|using) ai\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(created|imagined|edited|made) (with|by|using) ai\\b", RegexOption.IGNORE_CASE),
        Regex("\\bai[- ]edited\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsynthetic (media|content)\\b", RegexOption.IGNORE_CASE),
        Regex("\\baltered or synthetic\\b", RegexOption.IGNORE_CASE),
    )

    /** True when the screen shows one of the labels apps put on AI-made posts. */
    fun labelled(text: String?): Boolean = text != null && LABELS.any { it.containsMatchIn(text) }

    val LABEL_FOUND = Words(
        "This screen shows a label saying the picture or video was made or changed with AI. Don't trust it as real.",
        "इस स्क्रीन पर लिखा है कि यह तस्वीर या वीडियो AI से बना या बदला गया है। इसे सच मत मानिए।",          // needs native check
        "ఈ స్క్రీన్‌పై ఈ చిత్రం లేదా వీడియో AI తో చేసినది లేదా మార్చినది అని ఉంది. దాన్ని నిజం అనుకోకండి.")  // needs native check
    val NO_LABEL = Words(
        "I don't see an AI label on this screen. No label doesn't prove it's real. To check a photo, share it to Bharosa.",
        "इस स्क्रीन पर AI का कोई निशान नहीं दिखा। निशान न होने से यह सच साबित नहीं होता। तस्वीर जाँचनी हो तो भरोसा पर शेयर कीजिए।",  // needs native check
        "ఈ స్క్రీన్‌పై AI గుర్తు కనిపించలేదు. గుర్తు లేకపోతే నిజమని కాదు. ఫోటో చూడాలంటే భరోసాకు షేర్ చేయండి.")  // needs native check
}

/**
 * A screen with no readable words (a picture of a message, a post drawn as
 * an image): when Gemma on the phone can see, it copies out the words of the
 * screenshot Android gave the assistant, and the scam checklist reads those.
 * Never sent to the cloud AI. The model can misread, so this can only add a
 * warning; the checklist never says "safe" either way.
 */
object ShotPrompt {
    const val MAX_OUTPUT_TOKENS = 384
    val SYSTEM: String =
        "You read a screenshot of a phone screen for an elderly person in India. Copy out the words of the message or post " +
            "shown on it, as plain text, in the language they are written in. Do not explain, translate, judge or add anything."
    const val USER = "Copy out the words on this screen."

    /** The model's words, ready for the checklist; null when it gave none. */
    fun clean(raw: String?): String? {
        val t = raw?.trim()?.removePrefix("```text")?.removePrefix("```")?.removeSuffix("```")?.trim().orEmpty()
        return t.takeLast(ScamCheck.MAX_TEXT).ifBlank { null }
    }
}
