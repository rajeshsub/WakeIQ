package com.wakeiq.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.domain.model.MotionSensitivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

@InstrumentedOnly
class MotionDetector @Inject constructor(@ApplicationContext context: Context) {
    private val sensorManager = context.getSystemService(SensorManager::class.java)

    /** Emits when the movement of the last seconds looks like light sleep. Listens only while collected. */
    fun movements(sensitivity: MotionSensitivity): Flow<Unit> = callbackFlow {
        val window = MotionWindow(sensitivity.threshold)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                val strength = sqrt(x.pow(2) + y.pow(2) + z.pow(2)) - SensorManager.GRAVITY_EARTH
                if (window.add(abs(strength))) trySend(Unit)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer != null) sensorManager.registerListener(listener, accelerometer, SAMPLING_US)
        awaitClose { sensorManager.unregisterListener(listener) }
    }.conflate()

    private companion object {
        const val SAMPLING_US = 200_000
    }
}
