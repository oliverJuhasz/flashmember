package flashmember.ui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Gravity = 9.81

/** Feeds simulated movement to the detector and counts the shakes it reports. */
class ShakeDetectorTest {
    private val detector = ShakeDetector()
    private val noise = Random(7)
    private var time = 0.0
    private var shakes = 0

    /** [move] gives the acceleration without gravity, in m/s², at a number of seconds from its start. */
    private fun during(seconds: Double, samplesPerSecond: Int = 50, move: (Double) -> Triple<Double, Double, Double>) {
        repeat((seconds * samplesPerSecond).toInt()) { step ->
            val (x, y, z) = move(step.toDouble() / samplesPerSecond)
            fun rough() = noise.nextDouble(-0.3, 0.3)
            // The phone is held at an angle, so gravity is spread over two directions.
            val shaken = detector.onAcceleration(
                (x + rough()).toFloat(),
                (y + 0.6 * Gravity + rough()).toFloat(),
                (z + 0.8 * Gravity + rough()).toFloat(),
                (time * 1e9).toLong(),
            )
            if (shaken) shakes++
            time += 1.0 / samplesPerSecond
        }
    }

    private fun rest(seconds: Double) = during(seconds) { Triple(0.0, 0.0, 0.0) }

    private fun shake(seconds: Double, strength: Double = 32.0, perSecond: Double = 4.0, samplesPerSecond: Int = 50) =
        during(seconds, samplesPerSecond) { t ->
            val swing = strength * sin(2 * PI * perSecond * t)
            Triple(swing * 0.9, swing * 0.4, swing * 0.15)
        }

    @Test
    fun a_firm_shake_counts_once() {
        for ((strength, perSecond) in listOf(26.0 to 3.0, 32.0 to 4.0, 45.0 to 5.0, 60.0 to 6.0)) {
            rest(1.5)
            shakes = 0
            shake(0.9, strength, perSecond)
            rest(1.0)
            assertEquals(1, shakes, "strength $strength, $perSecond per second")
        }
    }

    @Test
    fun it_works_at_other_sensor_speeds() {
        for (samplesPerSecond in listOf(30, 100, 200)) {
            rest(1.5)
            shakes = 0
            shake(0.9, samplesPerSecond = samplesPerSecond)
            assertEquals(1, shakes, "$samplesPerSecond samples per second")
        }
    }

    @Test
    fun a_long_shake_still_counts_once() {
        rest(1.0)
        shake(8.0)
        rest(1.0)
        assertEquals(1, shakes)
    }

    @Test
    fun two_shakes_with_a_pause_count_twice() {
        rest(1.0)
        shake(0.8)
        rest(1.0)
        shake(0.8)
        assertEquals(2, shakes)
    }

    @Test
    fun walking_with_the_phone_in_hand_does_not_count() {
        rest(1.0)
        during(60.0) { t ->
            Triple(3 * sin(2 * PI * t), 2 * cos(2 * PI * t), 6 * sin(4 * PI * t))
        }
        assertEquals(0, shakes)
    }

    @Test
    fun brisk_walking_with_the_phone_in_a_pocket_does_not_count() {
        rest(1.0)
        during(60.0) { t ->
            // Peaks of 1.5 g, twice a second, with a sharp heel strike and a swinging leg.
            val step = 1.5 * Gravity * sin(4 * PI * t)
            val strike = 4 * exp(-40 * (t * 2 % 1))
            Triple(5 * sin(2 * PI * t), step * 0.8 + strike, step * 0.6)
        }
        assertEquals(0, shakes)
    }

    @Test
    fun a_shake_while_walking_counts_once() {
        rest(1.0)
        fun step(t: Double) = Triple(0.0, 8 * sin(4 * PI * t), 0.0)
        during(3.0, move = ::step)
        during(1.0) { t -> Triple(35 * sin(8 * PI * t), step(t).second, 0.0) }
        during(3.0, move = ::step)
        assertEquals(1, shakes)
    }

    @Test
    fun a_single_bump_and_its_rattle_do_not_count() {
        repeat(5) {
            rest(1.0)
            during(0.3, samplesPerSecond = 200) { t ->
                val rattle = 60 * exp(-25 * t) * cos(2 * PI * 30 * t)
                Triple(0.0, rattle * 0.3, rattle)
            }
        }
        assertEquals(0, shakes)
    }

    @Test
    fun slowly_turning_the_phone_over_does_not_count() {
        repeat(200) { step ->
            val angle = 2 * PI * step / 100
            if (detector.onAcceleration((Gravity * sin(angle)).toFloat(), 0f, (Gravity * cos(angle)).toFloat(), step * 20_000_000L)) shakes++
        }
        assertEquals(0, shakes)
    }
}
