package app.bharosa.core.flow

import java.util.concurrent.atomic.AtomicInteger

/**
 * Bharosa's own network calls since the app (process) started. The cloud AI is
 * Bharosa's only network use (FACTORY rule 2), and app/model/CloudEngine calls
 * [sent] once for every request it opens, whichever screen or service asked
 * (the request flow, step tasks, the screen tour, the camera, setup's check).
 * A request counts when it is tried, even if the network or the server then
 * fails, so the number never says less than what may have left the phone.
 *
 * The readout's header shows [total]; every Step line carries it as
 * `cloudCalls`; a meter line carries the requests one request needed
 * (the difference between two [total]s).
 */
object NetCalls : NetCounter()

/** A thread-safe count of requests tried; [NetCalls] is the app's one counter (tests make their own). */
open class NetCounter {
    private val count = AtomicInteger()

    /** Called just before a request goes out. Returns the new total. */
    fun sent(): Int = count.incrementAndGet()

    /** Requests tried since the process started. */
    val total: Int get() = count.get()
}
