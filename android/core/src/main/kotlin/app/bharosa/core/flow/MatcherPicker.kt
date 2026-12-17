package app.bharosa.core.flow

import app.bharosa.core.Matcher
import app.bharosa.core.Pick
import app.bharosa.core.Picker
import app.bharosa.core.Rung

/**
 * Ladder rung 3 as a Picker, over Matcher.match. A stand-in until the matcher
 * builder's Ladder lands: Flow takes any `(String) -> Pick?`, so the app can
 * pass `MatcherPicker::pick` today and the Ladder's pick later.
 */
object MatcherPicker : Picker {
    override val rung = Rung.KEYWORDS
    override fun pick(text: String): Pick? = Matcher.match(text)?.let {
        Pick(it.recipe, it.slots, rung, it.score.toDouble(), it.matched)
    }
}
