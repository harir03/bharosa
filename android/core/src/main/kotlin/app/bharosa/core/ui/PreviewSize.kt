package app.bharosa.core.ui

/**
 * The result sheet's picture is decoded small (review, 20 Dec). A shared or
 * picked photo can be 50 MP or more; decoded whole it takes hundreds of MB and
 * is more than Android's canvas will draw (it throws for a bitmap over about
 * 100 MB), so the sheet would crash. The sheet needs at most [MAX_SIDE] px.
 */
object PreviewSize {
    /** Longest side the sheet shows, in pixels. */
    const val MAX_SIDE = 1440

    /**
     * BitmapFactory's inSampleSize (a power of two) that brings a [w] x [h]
     * picture to at most [max] px on its long side. 0 when the size is unknown
     * (not a picture BitmapFactory can read).
     */
    fun sample(w: Int, h: Int, max: Int = MAX_SIDE): Int {
        if (w <= 0 || h <= 0 || max <= 0) return 0
        val long = maxOf(w, h)
        var s = 1
        while (long / s > max) s *= 2
        return s
    }
}
