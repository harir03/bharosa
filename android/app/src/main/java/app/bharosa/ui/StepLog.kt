package app.bharosa.ui

import java.io.File
import java.util.concurrent.Executors

/**
 * files/steps.jsonl: one Step.toJsonLine() per stage, plus one meter line
 * ("meter":true) per request. Appends run on one background thread, in order,
 * so the main thread never waits on the disk.
 */
class StepLog(val file: File) {
    private val io = Executors.newSingleThreadExecutor()

    fun append(jsonLine: String) {
        io.execute {
            try { file.appendText(jsonLine + "\n") } catch (_: Exception) { }
        }
    }

    fun close() = io.shutdown()
}
