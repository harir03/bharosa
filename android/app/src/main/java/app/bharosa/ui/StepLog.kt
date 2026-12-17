package app.bharosa.ui

import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * files/steps.jsonl: one Step.toJsonLine() per stage, plus one meter line
 * ("meter":true) per request. Appends run on one background thread, in order,
 * so the main thread never waits on the disk.
 */
class StepLog(val file: File) {
    private val io = Executors.newSingleThreadExecutor()

    /**
     * Review should-fix 10: a line that arrives after close() (a voice-thread
     * line or a posted callback after onDestroy) is dropped, not thrown on the
     * main thread as RejectedExecutionException.
     */
    fun append(jsonLine: String) {
        if (io.isShutdown) return
        try {
            io.execute {
                try { file.appendText(jsonLine + "\n") } catch (_: Exception) { }
            }
        } catch (_: RejectedExecutionException) { }
    }

    fun close() = io.shutdown()
}
