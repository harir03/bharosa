package app.bharosa.core.flow

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LatestTest {
    @Test fun anOlderAnswerArrivingLastIsDropped() {
        val l = Latest()
        val first = l.ask()
        val second = l.ask()
        assertTrue(l.isLatest(second), "the newer refresh is shown")
        assertFalse(l.isLatest(first), "the older refresh, finishing after it, is dropped")
    }

    @Test fun aSingleAskIsShown() {
        val l = Latest()
        assertTrue(l.isLatest(l.ask()))
    }

    @Test fun outOfOrderThreadsLeaveTheNewestList() {
        // Ten refreshes on their own threads, finishing in reverse order; only the last asked may land.
        val l = Latest()
        val pool = Executors.newFixedThreadPool(10)
        val shown = mutableListOf<Int>()
        val done = CountDownLatch(10)
        val go = CountDownLatch(1)
        val tickets = (0 until 10).map { l.ask() to it }
        for ((ticket, i) in tickets.reversed()) pool.execute {
            go.await()
            Thread.sleep((10 - i).toLong())
            synchronized(shown) { if (l.isLatest(ticket)) shown += i }
            done.countDown()
        }
        go.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(listOf(9), shown)
    }
}
