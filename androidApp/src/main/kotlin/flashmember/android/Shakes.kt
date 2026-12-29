package flashmember.android

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * One signal for every firm shake. The motion sensor is only on while somebody collects this, and a phone
 * without one never shakes.
 */
internal fun shakes(context: Context): Flow<Unit> = callbackFlow {
    val sensors = context.getSystemService(SensorManager::class.java)
    val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val detector = ShakeDetector()
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            if (detector.isShake(x, y, z, atMillis = event.timestamp / 1_000_000)) trySend(Unit)
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }
    if (accelerometer != null) sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
    awaitClose { sensors?.unregisterListener(listener) }
}

/** PLACEHOLDER: to be replaced by flashmember.ui.ShakeDetector. */
private class ShakeDetector {
    private var quietUntil = 0L

    fun isShake(x: Float, y: Float, z: Float, atMillis: Long): Boolean {
        val firm = sqrt(x * x + y * y + z * z) > 30f
        val shaken = firm && atMillis >= quietUntil
        if (firm) quietUntil = atMillis + 1_000
        return shaken
    }
}
