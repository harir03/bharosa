package app.bharosa.core.flow

import app.bharosa.core.RecipeId

/**
 * What undo will do to the phone, in plain words, one line per recipe (review N2).
 * The undo question reads these out, so the person knows the effect before the yes:
 * "Shall I undo my last change (Call ringing)? Then calls will be silent again."
 *
 * Each line follows what that recipe's undo() in app/.../Recipes.kt puts back:
 * - CALLS_SILENT: Sound.undo puts the ringer mode, ring volume and Do Not Disturb back.
 * - APP_NOTIFICATIONS: the Do Not Disturb filter goes back on.
 * - TEXT_TOO_SMALL, SCREEN_DIM: Display.undoFont / undoScreen put the old values back.
 * - TORCH_ON: the torch is switched off.
 * - VOLUME_UP: ring, media and call volume go back to the old levels.
 * - SET_ALARM: no public API deletes an alarm, so undo opens the clock's alarm list.
 * - DATA_SAVER, CALENDAR_ADD, NAVIGATE: no undo (RecipeBridge.undo is null); the line says so.
 *
 * Lines start in lower case in English, because they follow "Then ".
 * Every Hindi and Telugu line: needs native check.
 */
object UndoPreview {
    val LINES: Map<RecipeId, Words> = mapOf(
        RecipeId.CALLS_SILENT to Words(
            "calls will be silent again",
            "कॉल फिर से बिना घंटी के आएँगी",                          // needs native check
            "కాల్స్ మళ్ళీ మోగవు",                                    // needs native check
        ),
        RecipeId.APP_NOTIFICATIONS to Words(
            "Do Not Disturb will be on again, so app messages may stay quiet",
            "डू नॉट डिस्टर्ब फिर से चालू होगा, ऐप के मैसेज की आवाज़ नहीं आएगी",  // needs native check
            "డూ నాట్ డిస్టర్బ్ మళ్ళీ ఆన్ అవుతుంది, యాప్ మెసేజుల శబ్దం రాదు",      // needs native check
        ),
        RecipeId.MESSAGES_LATE to Words(
            "the battery setting stays as it is, because you chose it on the page yourself",
            "बैटरी की सेटिंग वैसी ही रहेगी, क्योंकि आपने उसे पेज पर खुद चुना है",        // needs native check
            "బ్యాటరీ సెట్టింగ్ అలాగే ఉంటుంది, ఎందుకంటే మీరే ఆ పేజీలో ఎంచుకున్నారు",      // needs native check
        ),
        RecipeId.TEXT_TOO_SMALL to Words(
            "the letters will be small again",
            "अक्षर फिर से छोटे हो जाएँगे",                               // needs native check
            "అక్షరాలు మళ్ళీ చిన్నవి అవుతాయి",                              // needs native check
        ),
        RecipeId.SCREEN_DIM to Words(
            "the screen will be dim again",
            "स्क्रीन फिर से धीमी हो जाएगी",                               // needs native check
            "స్క్రీన్ మళ్ళీ మసకగా అవుతుంది",                               // needs native check
        ),
        RecipeId.TORCH_ON to Words(
            "the torch will go off",
            "टॉर्च बंद हो जाएगी",                                       // needs native check
            "టార్చ్ ఆగిపోతుంది",                                        // needs native check
        ),
        RecipeId.VOLUME_UP to Words(
            "the volume will go back down",
            "आवाज़ फिर से कम हो जाएगी",                                  // needs native check
            "వాల్యూమ్ మళ్ళీ తగ్గుతుంది",                                  // needs native check
        ),
        RecipeId.SET_ALARM to Words(
            "the alarm list will open so you can delete the alarm yourself",
            "अलार्म की सूची खुलेगी, वहाँ आप अलार्म खुद हटा सकते हैं",            // needs native check
            "అలారం లిస్ట్ తెరుచుకుంటుంది, అక్కడ మీరే అలారం తీసేయవచ్చు",         // needs native check
        ),
        RecipeId.DATA_SAVER to Words(
            "the internet setting stays as it is, because I can't put that one back myself",
            "इंटरनेट की सेटिंग वैसी ही रहेगी, उसे मैं खुद वापस नहीं कर सकता",       // needs native check
            "ఇంటర్నెట్ సెట్టింగ్ అలాగే ఉంటుంది, దాన్ని నేను వెనక్కి పెట్టలేను",       // needs native check
        ),
        RecipeId.PHONE_FULL to Words(
            "the videos stay in the bin; you can get them back from the Photos or Files app for 30 days",
            "वीडियो बिन में रहेंगे; 30 दिन तक फ़ोटो या फ़ाइल ऐप से वापस ला सकते हैं",       // needs native check
            "వీడియోలు బిన్‌లోనే ఉంటాయి; 30 రోజుల వరకు ఫోటోలు లేదా ఫైల్స్ యాప్ నుండి వెనక్కి తెచ్చుకోవచ్చు", // needs native check
        ),
        RecipeId.CALENDAR_ADD to Words(
            "the calendar entry stays, because I can't remove it myself",
            "कैलेंडर की एंट्री रहेगी, उसे मैं खुद नहीं हटा सकता",                // needs native check
            "క్యాలెండర్ ఎంట్రీ అలాగే ఉంటుంది, దాన్ని నేను తీసేయలేను",            // needs native check
        ),
        RecipeId.NAVIGATE to Words(
            "the map stays as it is, because I can't close it myself",
            "नक्शा वैसा ही रहेगा, उसे मैं खुद बंद नहीं कर सकता",                 // needs native check
            "మ్యాప్ అలాగే ఉంటుంది, దాన్ని నేను మూయలేను",                     // needs native check
        ),
    )

    private val FALLBACK = Words("it will go back to how it was", "पहले जैसा हो जाएगा", "ముందు ఉన్నట్టు అవుతుంది")  // needs native check

    fun line(id: RecipeId): Words = LINES[id] ?: FALLBACK

    /** Every effect, in the order the changes were made: "calls will be silent again and the torch will go off". */
    fun effects(ids: List<RecipeId>): Words {
        fun join(tag: String, and: String): String {
            val xs = ids.distinct().map { line(it).get(tag) }
            return if (xs.size <= 1) xs.joinToString("") else xs.dropLast(1).joinToString(", ") + and + xs.last()
        }
        return Words(join("en", " and "), join("hi", " और "), join("te", ", "))
    }
}
