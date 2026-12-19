package app.bharosa.ui

import app.bharosa.Say

/**
 * Words for a "full" APK, the one with the Gemma model built in
 * (model/BundledModel.kt): the model screen then has nothing to download or
 * pick. English and Hindi only; the third field repeats the English until
 * Say loses it in the merge. // te removed in merge
 */
object BundleWords {
    private fun w(en: String, hi: String) = Say(en, hi, en)   // te removed in merge

    val MENU = w("Gemma model (built in)", "जेम्मा मॉडल (पहले से है)")                                   // needs native check
    val STEPS = w(
        "The Gemma model is built into this copy of Bharosa. There is nothing to download or pick: it starts by itself each time Bharosa opens, on this phone, without the internet.",
        "जेम्मा मॉडल भरोसा की इस कॉपी में पहले से है। कुछ डाउनलोड करने या चुनने की ज़रूरत नहीं: भरोसा खुलते ही यह अपने आप इसी फ़ोन पर, बिना इंटरनेट के, शुरू होता है।",   // needs native check
    )
    val FAILED = w(
        "The built-in model did not start. Bharosa still works with keywords.",
        "पहले से रखा मॉडल शुरू नहीं हुआ। भरोसा शब्दों से अब भी काम करता है।",                               // needs native check
    )
}
