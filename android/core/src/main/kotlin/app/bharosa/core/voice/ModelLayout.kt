package app.bharosa.core.voice

import java.io.File
import java.util.Properties

/*
 * Where Bharosa looks for its speech models, and how one model folder is read.
 * Pure Kotlin (java.io only), so it is unit-tested on the JVM.
 *
 * Layout under a models root (the app passes its external files dir first,
 * /sdcard/Android/data/app.bharosa/files/models, then its internal files dir):
 *
 *   models/
 *     asr-hi/   tokens.txt + one CTC .onnx, or encoder/decoder/joiner .onnx
 *               model.properties (optional, written by tools/models/fetch_models.*)
 *     asr-te/   same
 *     asr-en/   same (optional; English uses Android's recognizer without it)
 *     vad/      silero_vad.onnx (optional; without it an energy gate ends the utterance)
 */
object ModelLayout {
    const val MODELS = "models"
    const val VAD_DIR = "vad"
    const val VAD_FILE = "silero_vad.onnx"
    const val MANIFEST = "model.properties"
    const val TOKENS = "tokens.txt"

    /** Holds how many native loads of this model started and never finished; deleted when a load ends. Two means skip it. */
    const val LOADING_MARKER = ".loading"

    fun asrDirName(langCode: String) = "asr-$langCode"
}

enum class AsrKind(val label: String, val sherpaModelType: String) {
    /** IndicConformer CTC exports. sherpa-onnx reads the type from the file's metadata, so modelType stays empty. */
    NEMO_CTC("NeMo CTC", ""),
    NEMO_TRANSDUCER("NeMo transducer", "nemo_transducer"),
}

/** File names (relative to the model folder) for one recognizer. */
data class AsrFiles(
    val kind: AsrKind,
    val tokens: String,
    val model: String? = null,
    val encoder: String? = null,
    val decoder: String? = null,
    val joiner: String? = null,
) {
    fun all(): List<String> = listOfNotNull(tokens, model, encoder, decoder, joiner)

    /** The file the readout names: the CTC model, or the encoder of a transducer. */
    val mainFile get() = model ?: encoder ?: tokens
}

sealed interface AsrLookup {
    data class Found(
        val langCode: String,
        val dir: File,
        val files: AsrFiles,
        val label: String,
        /** Mel bins; IndicConformer uses 80. sherpa-onnx keeps this for NeMo CTC models, so a different export sets feature_dim=. */
        val featureDim: Int = 80,
    ) : AsrLookup {
        fun path(name: String) = File(dir, name).path
    }
    data class Missing(val reason: String) : AsrLookup
}

/** What [detectAsrFiles] decided from the names in one folder. */
sealed interface Detection {
    data class Ok(val files: AsrFiles) : Detection
    data class Problem(val reason: String) : Detection
}

/**
 * Decides which files in a model folder make the recognizer, from file names only.
 *
 * [manifest] keys (all optional): type = ctc | transducer, model, encoder, decoder,
 * joiner, tokens (and, read by ModelStore: name, feature_dim, size.<file>). When type is given, the named files are used as they are.
 * Otherwise: three .onnx files named encoder/decoder/joiner make a transducer,
 * and a single .onnx file (or a single one with "int8" in its name) makes a CTC
 * model. Anything else is a Problem, never a guess.
 */
fun detectAsrFiles(names: Collection<String>, manifest: Map<String, String> = emptyMap()): Detection {
    val present = names.toSet()
    val tokens = manifest["tokens"] ?: ModelLayout.TOKENS
    fun missing(list: List<String>) = list.filter { it !in present }

    when (manifest["type"]?.trim()?.lowercase()) {
        null, "" -> Unit
        "ctc" -> {
            val model = manifest["model"] ?: return Detection.Problem("${ModelLayout.MANIFEST} says type=ctc but names no model=")
            val absent = missing(listOf(tokens, model))
            return if (absent.isEmpty()) Detection.Ok(AsrFiles(AsrKind.NEMO_CTC, tokens, model = model))
            else Detection.Problem("${ModelLayout.MANIFEST} names files that are not in the folder: ${absent.joinToString()}")
        }
        "transducer" -> {
            val e = manifest["encoder"]; val d = manifest["decoder"]; val j = manifest["joiner"]
            if (e == null || d == null || j == null) return Detection.Problem("${ModelLayout.MANIFEST} says type=transducer but lacks encoder=, decoder= or joiner=")
            val absent = missing(listOf(tokens, e, d, j))
            return if (absent.isEmpty()) Detection.Ok(AsrFiles(AsrKind.NEMO_TRANSDUCER, tokens, encoder = e, decoder = d, joiner = j))
            else Detection.Problem("${ModelLayout.MANIFEST} names files that are not in the folder: ${absent.joinToString()}")
        }
        else -> return Detection.Problem("${ModelLayout.MANIFEST} has type=${manifest["type"]}; use ctc or transducer")
    }

    if (tokens !in present) return Detection.Problem("no $tokens")
    val onnx = present.filter { it.endsWith(".onnx", ignoreCase = true) }.sorted()
    if (onnx.isEmpty()) return Detection.Problem("no .onnx file")

    fun role(word: String): Pair<String?, String?> {
        val c = onnx.filter { it.contains(word, ignoreCase = true) }
        return pickOne(c, word)
    }
    val (enc, encWhy) = role("encoder")
    val (dec, decWhy) = role("decoder")
    val (joi, joiWhy) = role("joiner")
    val anyRole = onnx.any { n -> listOf("encoder", "decoder", "joiner").any { n.contains(it, ignoreCase = true) } }
    if (anyRole) {
        val why = listOfNotNull(encWhy, decWhy, joiWhy)
        if (why.isNotEmpty()) return Detection.Problem(why.joinToString("; "))
        if (enc == null || dec == null || joi == null) {
            val lacking = listOf("encoder" to enc, "decoder" to dec, "joiner" to joi).filter { it.second == null }.map { it.first }
            return Detection.Problem("transducer files incomplete: no ${lacking.joinToString(", ")} .onnx")
        }
        return Detection.Ok(AsrFiles(AsrKind.NEMO_TRANSDUCER, tokens, encoder = enc, decoder = dec, joiner = joi))
    }
    val (model, why) = pickOne(onnx, "model")
    return if (model != null) Detection.Ok(AsrFiles(AsrKind.NEMO_CTC, tokens, model = model))
    else Detection.Problem(why ?: "no model")
}

/** One candidate, or the one with "int8" in its name; otherwise a reason. */
private fun pickOne(candidates: List<String>, what: String): Pair<String?, String?> {
    if (candidates.isEmpty()) return null to null
    if (candidates.size == 1) return candidates[0] to null
    val int8 = candidates.filter { it.contains("int8", ignoreCase = true) }
    if (int8.size == 1) return int8[0] to null
    return null to "several $what .onnx files (${candidates.joinToString()}); keep one or name it in ${ModelLayout.MANIFEST}"
}

/**
 * Checks sizes recorded by the fetch script (`size.<file>=<bytes>` in the manifest)
 * and refuses empty files. A half-pushed model would otherwise reach the native
 * loader, which can abort the whole app instead of throwing.
 */
fun checkSizes(files: AsrFiles, actualSize: (String) -> Long, manifest: Map<String, String>): String? {
    for (name in files.all()) {
        val got = actualSize(name)
        if (got <= 0L) return "$name is empty"
        val want = manifest["size.$name"]?.trim()?.toLongOrNull() ?: continue
        if (got != want) return "$name is $got bytes, expected $want (push it again)"
    }
    return null
}

object ModelStore {
    /** First root that has a folder for [langCode] wins, so a pushed model overrides an internal one. */
    fun findAsr(roots: List<File>, langCode: String): AsrLookup {
        val dirName = ModelLayout.asrDirName(langCode)
        val dir = roots.map { File(it, dirName) }.firstOrNull { it.isDirectory }
            ?: return AsrLookup.Missing("no ${ModelLayout.MODELS}/$dirName folder in ${roots.joinToString { it.path }}")
        val names = dir.list()?.toList() ?: return AsrLookup.Missing("cannot read ${dir.path}")
        val manifest = readManifest(File(dir, ModelLayout.MANIFEST))
        return when (val d = detectAsrFiles(names, manifest)) {
            is Detection.Problem -> AsrLookup.Missing("$dirName: ${d.reason}")
            is Detection.Ok -> {
                val bad = checkSizes(d.files, { File(dir, it).length() }, manifest)
                if (bad != null) AsrLookup.Missing("$dirName: $bad")
                else AsrLookup.Found(
                    langCode, dir, d.files,
                    label = manifest["name"]?.takeIf { it.isNotBlank() } ?: "$dirName/${d.files.mainFile}",
                    featureDim = manifest["feature_dim"]?.toIntOrNull()?.takeIf { it in 40..256 } ?: 80,
                )
            }
        }
    }

    fun findVad(roots: List<File>): File? =
        roots.map { File(File(it, ModelLayout.VAD_DIR), ModelLayout.VAD_FILE) }.firstOrNull { it.isFile && it.length() > 0 }

    /** Count held by a [ModelLayout.LOADING_MARKER] file: 0 if absent, 1 if unreadable. */
    fun unfinishedLoads(marker: File): Int = try {
        if (marker.isFile) marker.readText().trim().toIntOrNull()?.coerceAtLeast(1) ?: 1 else 0
    } catch (_: Exception) {
        1
    }

    fun readManifest(file: File): Map<String, String> {
        if (!file.isFile) return emptyMap()
        return try {
            val p = Properties()
            file.reader(Charsets.UTF_8).use { p.load(it) }
            p.stringPropertyNames().associateWith { p.getProperty(it).trim() }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
