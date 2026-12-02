package ua.kpi.transformermonitoringsystem.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

data class Vector3Reading(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val magnitude: Float = 0f,
    val timestamp: Long = 0L
)

// Функції обгортки над сенсорами

@Singleton
class HardwareSensorManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun observeMagneticField(): Flow<Vector3Reading> = observeTriAxisSensor(
        sensorType = Sensor.TYPE_MAGNETIC_FIELD,
        computeMagnitude = { x, y, z -> sqrt(x * x + y * y + z * z) }
    )

    fun observeAccelerometer(): Flow<Vector3Reading> = observeTriAxisSensor(
        sensorType = Sensor.TYPE_ACCELEROMETER,
        computeMagnitude = { x, y, z ->
            val totalAcceleration = sqrt(x * x + y * y + z * z)
            abs(totalAcceleration - SensorManager.GRAVITY_EARTH)
        }
    )

    private fun observeTriAxisSensor(
        sensorType: Int,
        computeMagnitude: (Float, Float, Float) -> Float
    ): Flow<Vector3Reading> = callbackFlow {
        val sensor = sensorManager.getDefaultSensor(sensorType)
        if (sensor == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                trySend(
                    Vector3Reading(
                        x = x,
                        y = y,
                        z = z,
                        magnitude = computeMagnitude(x, y, z),
                        timestamp = System.currentTimeMillis()
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
