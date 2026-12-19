package app.bharosa.core.embed

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class VectorsTest {
    @Test fun meanPoolSkipsPaddedTokens() {
        val hidden = floatArrayOf(1f, 2f, 3f, 4f, 100f, 100f)   // 3 tokens x 2 dims; the last is padding
        assertContentEquals(floatArrayOf(2f, 3f), Vectors.meanPool(hidden, 3, 2, intArrayOf(1, 1, 0)))
    }

    @Test fun normalizeAndCosine() {
        val v = Vectors.normalize(floatArrayOf(3f, 4f))
        assertEquals(0.6f, v[0], 1e-6f); assertEquals(0.8f, v[1], 1e-6f)
        assertEquals(1f, Vectors.cosine(floatArrayOf(1f, 2f), floatArrayOf(2f, 4f)), 1e-6f)
        assertEquals(0f, Vectors.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6f)
        assertEquals(0f, Vectors.cosine(floatArrayOf(0f, 0f), floatArrayOf(1f, 1f)))
        assertContentEquals(floatArrayOf(0f, 0f), Vectors.normalize(floatArrayOf(0f, 0f)))
    }
}
