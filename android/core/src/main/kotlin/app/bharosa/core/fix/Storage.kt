package app.bharosa.core.fix

/**
 * PHONE_FULL ("my phone is full", "no space"). Reads free space (StatFs) and
 * counts videos older than a year that are not favourites (MediaStore).
 *
 * The fix moves those videos to the bin, never deletes them: Bharosa asks
 * the elder first, then Android asks again in its own dialog
 * (MediaStore.createTrashRequest, Android 11+), and the bin keeps them for
 * about 30 days, so a wrong yes can be put back from the Photos or Files
 * app. This is the only recipe that removes anything; Risk.kt says why a
 * yes alone would not be enough. On Android 10, or with no old videos, it
 * opens the storage page instead.
 */
data class StorageState(
    val freeBytes: Long,
    val totalBytes: Long,
    /** Bharosa may read the video list (READ_MEDIA_VIDEO granted). */
    val videosReadable: Boolean,
    val oldVideos: Int,
    val oldVideoBytes: Long,
    /** MediaStore.createTrashRequest exists (Android 11+). */
    val canTrash: Boolean,
)

enum class StorageAction(val readout: String) {
    TRASH_OLD_VIDEOS("MediaStore.createTrashRequest for videos older than a year (Android asks again; bin keeps them ~30 days)"),
    OPEN_STORAGE_PAGE("open ACTION_INTERNAL_STORAGE_SETTINGS"),
}

data class StoragePlan(
    val fault: Boolean,
    val action: StorageAction?,
    val blockedBy: Permission?,
    val readout: List<String>,
    val say: Tri,
)

object Storage {
    /** Nearly full: under 10% free, or under 2 GB free. */
    const val LOW_PERCENT = 10
    const val LOW_BYTES = 2_000_000_000L
    const val OLD_DAYS = 365

    fun low(s: StorageState): Boolean =
        s.totalBytes > 0 && (s.freeBytes * 100 < s.totalBytes * LOW_PERCENT || s.freeBytes < LOW_BYTES)

    /** "3.4 GB" with one decimal; "0.2 GB" for small amounts. Decimal GB, as phones show it. */
    fun gb(bytes: Long): String {
        val tenths = (bytes.coerceAtLeast(0) + 50_000_000L) / 100_000_000L
        return "${tenths / 10}.${tenths % 10} GB"
    }

    fun readout(s: StorageState): List<String> = listOfNotNull(
        "Free space: ${gb(s.freeBytes)} of ${gb(s.totalBytes)}" + if (low(s)) " (LOW)" else "",
        if (s.videosReadable) "Videos older than $OLD_DAYS days, not favourites: ${s.oldVideos} (${gb(s.oldVideoBytes)})"
        else Common.permissionLine(Permission.VIDEOS, false),
        "Move to bin: " + if (s.canTrash) "available (Android 11+)" else "not on this Android version",
    )

    fun decide(s: StorageState): StoragePlan {
        val lines = readout(s)
        if (!low(s)) return StoragePlan(false, null, null, lines + "Fault: none (space is fine)",
            Tri("Your phone has ${gb(s.freeBytes)} free, so space is fine.",
                "आपके फ़ोन में ${gb(s.freeBytes)} जगह खाली है, जगह ठीक है।",              // needs native check
                "మీ ఫోన్‌లో ${gb(s.freeBytes)} ఖాళీ ఉంది, స్థలం సరిపోతుంది."))            // needs native check
        if (!s.videosReadable && s.canTrash) return StoragePlan(true, StorageAction.TRASH_OLD_VIDEOS, Permission.VIDEOS,
            lines + listOf("Fault: storage low", "Plan: count old videos (blocked: needs ${Permission.VIDEOS.readout})"),
            Tri("Your phone is nearly full, only ${gb(s.freeBytes)} free. Shall I look for old videos? I need your OK to see them first.",
                "आपका फ़ोन लगभग भर गया है, सिर्फ़ ${gb(s.freeBytes)} खाली है। क्या मैं पुराने वीडियो देखूँ? पहले उन्हें देखने की अनुमति चाहिए।", // needs native check
                "మీ ఫోన్ దాదాపు నిండిపోయింది, ${gb(s.freeBytes)} మాత్రమే ఖాళీ. పాత వీడియోలు చూడమంటారా? ముందు వాటిని చూసే అనుమతి కావాలి."))   // needs native check
        if (s.canTrash && s.oldVideos > 0) return StoragePlan(true, StorageAction.TRASH_OLD_VIDEOS, null,
            lines + listOf("Fault: storage low", "Plan: " + StorageAction.TRASH_OLD_VIDEOS.readout),
            Tri("Your phone is nearly full, only ${gb(s.freeBytes)} free. There are ${s.oldVideos} videos older than a year, ${gb(s.oldVideoBytes)}. " +
                    "Shall I move them to the bin? You can get them back for 30 days.",
                "आपका फ़ोन लगभग भर गया है, सिर्फ़ ${gb(s.freeBytes)} खाली है। एक साल से पुराने ${s.oldVideos} वीडियो हैं, ${gb(s.oldVideoBytes)}। " +
                    "क्या मैं इन्हें बिन में डाल दूँ? 30 दिन तक आप इन्हें वापस ला सकते हैं।",                 // needs native check
                "మీ ఫోన్ దాదాపు నిండిపోయింది, ${gb(s.freeBytes)} మాత్రమే ఖాళీ. ఏడాది కంటే పాత వీడియోలు ${s.oldVideos} ఉన్నాయి, ${gb(s.oldVideoBytes)}. " +
                    "వాటిని బిన్‌లో వేయమంటారా? 30 రోజుల వరకు వెనక్కి తెచ్చుకోవచ్చు."))                  // needs native check
        return StoragePlan(true, StorageAction.OPEN_STORAGE_PAGE, null,
            lines + listOf("Fault: storage low", "Plan: " + StorageAction.OPEN_STORAGE_PAGE.readout +
                if (!s.canTrash) " (no bin before Android 11)" else " (no old videos)"),
            Tri("Your phone is nearly full, only ${gb(s.freeBytes)} free. Shall I open the storage page, so we can see what takes the space?",
                "आपका फ़ोन लगभग भर गया है, सिर्फ़ ${gb(s.freeBytes)} खाली है। क्या मैं स्टोरेज पेज खोलूँ, ताकि देखें जगह किसने ली है?", // needs native check
                "మీ ఫోన్ దాదాపు నిండిపోయింది, ${gb(s.freeBytes)} మాత్రమే ఖాళీ. స్టోరేజ్ పేజీ తెరవమంటారా? స్థలం దేనికి పోయిందో చూద్దాం."))   // needs native check
    }

    /** Said while Android's own "move to bin?" dialog is up. */
    val ANDROID_ASKS = Tri("Android will ask you too. Tap Allow to move them to the bin.",
        "अब एंड्रॉयड भी पूछेगा। बिन में डालने के लिए 'अनुमति दें' दबाइए।",       // needs native check
        "ఇప్పుడు ఆండ్రాయిడ్ కూడా అడుగుతుంది. బిన్‌లో వేయడానికి 'అనుమతించు' నొక్కండి.") // needs native check

    val PAGE_GUIDE = Tri("This page shows what takes the space. Photos and videos are usually the biggest.",
        "यह पेज दिखाता है कि जगह किसने ली है। आमतौर पर फ़ोटो और वीडियो सबसे बड़े होते हैं।",  // needs native check
        "స్థలం దేనికి పోయిందో ఈ పేజీ చూపిస్తుంది. సాధారణంగా ఫోటోలు, వీడియోలు ఎక్కువ తీసుకుంటాయి.") // needs native check

    /**
     * After the fix. Trash path: PASS when fewer old videos are left than
     * before (the elder tapped Allow), FAIL when the count did not change
     * (Deny, or the dialog was closed). Page path: PASS only if space is no
     * longer low, else CANNOT READ (the elder may still be choosing).
     */
    fun verify(action: StorageAction, before: StorageState, after: StorageState): Verdict = when (action) {
        StorageAction.TRASH_OLD_VIDEOS -> {
            val moved = before.oldVideos - after.oldVideos
            if (moved > 0) Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "$moved old videos in the bin; free ${gb(after.freeBytes)}")),
                Tri("Done. $moved videos are in the bin, and the phone has ${gb(after.freeBytes)} free.",
                    "हो गया। $moved वीडियो बिन में हैं, फ़ोन में अब ${gb(after.freeBytes)} खाली है।",     // needs native check
                    "అయిపోయింది. $moved వీడియోలు బిన్‌లో ఉన్నాయి, ఫోన్‌లో ఇప్పుడు ${gb(after.freeBytes)} ఖాళీ.")) // needs native check
            else Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "old videos still ${after.oldVideos}; nothing moved")),
                Tri("Nothing was moved. Your videos are all still there.",
                    "कुछ नहीं हटाया गया। आपके सारे वीडियो वहीं हैं।",          // needs native check
                    "ఏమీ తీసేయలేదు. మీ వీడియోలన్నీ అలాగే ఉన్నాయి."))          // needs native check
        }
        StorageAction.OPEN_STORAGE_PAGE ->
            if (!low(after)) Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "free ${gb(after.freeBytes)}")),
                Tri("Good. The phone has ${gb(after.freeBytes)} free now.", "बढ़िया। फ़ोन में अब ${gb(after.freeBytes)} खाली है।", // needs native check
                    "బాగుంది. ఫోన్‌లో ఇప్పుడు ${gb(after.freeBytes)} ఖాళీ ఉంది."))                                        // needs native check
            else Verdict(Result.CANNOT_READ, listOf(Common.verifyLine(Result.CANNOT_READ, "free ${gb(after.freeBytes)}, still low")),
                Tri("The phone still has only ${gb(after.freeBytes)} free. Tell me if you want to look at old videos.",
                    "फ़ोन में अब भी सिर्फ़ ${gb(after.freeBytes)} खाली है। पुराने वीडियो देखने हों तो बताइए।",   // needs native check
                    "ఫోన్‌లో ఇంకా ${gb(after.freeBytes)} మాత్రమే ఖాళీ. పాత వీడియోలు చూడాలంటే చెప్పండి."))    // needs native check
    }
}
