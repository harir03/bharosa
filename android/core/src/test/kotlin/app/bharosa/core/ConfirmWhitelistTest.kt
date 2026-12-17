package app.bharosa.core

import app.bharosa.core.Confirm.Answer.NO
import app.bharosa.core.Confirm.Answer.UNCLEAR
import app.bharosa.core.Confirm.Answer.YES
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Review B10 (candidate/1 round 3): Confirm.read is a whitelist. Every word
 * must be a yes word or a short filler, so an unknown word can only cost a
 * question, never a fix. // needs native check
 */
class ConfirmWhitelistTest {

    private fun expect(want: Confirm.Answer, vararg said: String) {
        for (s in said) assertEquals(want, Confirm.read(s), "\"$s\"")
    }

    /** "OK, leave it / let it go / forget it": a refusal. */
    @Test fun reviewB10RefusalsAreNo() = expect(NO,
        "ok forget it", "ok skip", "ok skip it", "ok leave", "ok let it go",
        "theek hai chhod do", "haan chhodiye", "haan jaane do", "theek hai jane dijiye", "ठीक है छोड़ दो", "हाँ जाने दो",
        "sare vadileyandi", "sare vadileyi", "sare vadilei", "sare aapandi", "సరే వదిలేయండి", "సరే ఆపండి",
        "avunu ledu", "అవును లేదు")

    /** A question back, "go on", or a phone greeting: not a yes. */
    @Test fun reviewB10AskBackIsUnclear() = expect(UNCLEAR,
        "haan kyun", "haan kyon", "haan kaise", "haan kab", "haan kaun", "haan kaun bol raha hai",
        "yes why", "yes who", "sare enduku", "avunu evaru", "avunu ela",
        "haan bolo", "haan ji bolo", "हाँ जी बोलिए", "हाँ जी, बोलिए", "haan ji boliye", "sare cheppandi",
        "haan hello", "hello haan", "yes hello", "go on", "ok go on")

    /** Typed "?" asks; it does not answer. */
    @Test fun typedQuestionMarkIsUnclear() = expect(UNCLEAR, "haan?", "yes?", "okay?", "ok?", "సరే?", "हाँ?")

    /** Words the lists never thought of: UNCLEAR, never YES. */
    @Test fun unknownWordBesideYesIsUnclear() = expect(UNCLEAR,
        "haan kya hua", "yes the blue one", "ok mummy", "haan beta", "sare amma ekkada", "haan woh", "yes maybe",
        "haan kar do ya", "ok but", "ji", "please", "accha", "na")

    /** What must stay YES with the whitelist (every YES the older tests ask for, plus a few fillers). */
    @Test fun yesAndFillersStayYes() = expect(YES,
        "haan kar do", "theek hai", "haan karo na", "yes", "సరే", "हाँ कर दीजिए", "ok do it", "ok, now do it",
        "yes noted", "yes now", "ok I know", "yes I know", "yes please", "jee haan", "जी हाँ बिल्कुल", "theek hai ji",
        "సరే అండి", "అలాగే చేయండి", "avunu andi", "చేయండి సార్", "sare cheyyi", "abhi karo", "haan ji", "haan ji kar dijiye",
        "accha theek hai", "ok ok", "zaroor", "haan kijiye", "go ahead", "please do", "yes sir")
}
