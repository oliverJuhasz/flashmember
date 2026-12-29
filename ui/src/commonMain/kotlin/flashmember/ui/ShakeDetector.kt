package flashmember.ui

import kotlin.math.sqrt

/**
 * Turns the movement of a phone into a single "shaken" signal.
 *
 * A firm shake is a few strong strokes back and forth, quickly one after another. Walking has the rhythm
 * but not the strength, a bump has the strength but only one direction, and the rattle after a bump goes
 * back and forth faster than a hand can.
 */
class ShakeDetector {
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private var lastSample: Long? = null

    private var strokes = 0
    private var strokeX = 0f
    private var strokeY = 0f
    private var strokeZ = 0f
    private var strokeStarted = 0L

    private var fired = false
    private var lastStrong = 0L

    /**
     * Takes the next reading of the accelerometer, gravity included, in m/s². Returns true once per shake,
     * however long it lasts.
     */
    fun onAcceleration(x: Float, y: Float, z: Float, timeNanos: Long): Boolean {
        val previous = lastSample
        lastSample = timeNanos
        if (previous == null || timeNanos - previous > LongestGap) {
            gravityX = x
            gravityY = y
            gravityZ = z
            strokes = 0
            fired = false
            return false
        }

        // Gravity is what stays when the movement is averaged out.
        val elapsed = (timeNanos - previous).toFloat()
        val share = elapsed / (GravityTime + elapsed)
        gravityX += (x - gravityX) * share
        gravityY += (y - gravityY) * share
        gravityZ += (z - gravityZ) * share
        val moveX = x - gravityX
        val moveY = y - gravityY
        val moveZ = z - gravityZ
        val strength = sqrt(moveX * moveX + moveY * moveY + moveZ * moveZ)
        if (strength < StrongMove) return false

        // The same shake goes on until the phone has been quiet for a while.
        if (fired && timeNanos - lastStrong < QuietTime) {
            lastStrong = timeNanos
            return false
        }
        fired = false
        lastStrong = timeNanos

        val sinceStroke = timeNanos - strokeStarted
        val along = moveX * strokeX + moveY * strokeY + moveZ * strokeZ
        when {
            strokes == 0 || sinceStroke > LongestStroke -> strokes = 1
            along < 0 && sinceStroke >= ShortestStroke -> strokes++
            else -> return false
        }
        strokeX = moveX
        strokeY = moveY
        strokeZ = moveZ
        strokeStarted = timeNanos
        if (strokes < StrokesInShake) return false

        strokes = 0
        fired = true
        return true
    }

    private companion object {
        const val Millisecond = 1_000_000L

        /** In m/s², on top of gravity. Brisk walking stays below 1.5 g, a firm shake goes well over 2 g. */
        const val StrongMove = 18f
        const val StrokesInShake = 4
        const val ShortestStroke = 45 * Millisecond
        const val LongestStroke = 260 * Millisecond
        const val QuietTime = 700 * Millisecond
        const val GravityTime = 600f * Millisecond

        /** After a pause this long, the sensor was off and the phone may be held differently. */
        const val LongestGap = 1_000 * Millisecond
    }
}
