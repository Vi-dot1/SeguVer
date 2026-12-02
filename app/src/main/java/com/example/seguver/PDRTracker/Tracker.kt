package com.example.opencvtest.PDRZoneTracker

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import android.util.Log

class Tracker(
    context: Context,
    private val maxDistanceMeters: Float=0f,
    private val maxHeightShiftMeters: Float=0f
) : SensorEventListener {

    // el todopoderoso SENSORMANAGER
    private val sensorManager: SensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // Y los sensores:

    private val acelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)


    // La distancia por paso promedio esta entre 0.67 y 0.76 metros
    // la exactitud es imposible
    private val avgStepLength: Float = 0.72f
    private val StepTimeMin: Long = 750L // 0.6 segundos
    private val stepTresholdMin: Float = 9.5f
    private val stepTresholdMax: Float = 11f

    private var lastStepTime: Long = System.currentTimeMillis()

    // El angulo horizontal, gracias wikipedia
    private var currentAzimuth = 0f

    // Posicion senital
    private var yPos: Float = 0f
    private var xPos: Float = 0f
    private var tracking: Boolean = false
    private var baselinePressureHpa: Float? = null
    private var currentAltitudeDelta: Float = 0f


    // Por supuesto que esta madre tiene trigonometria
    // ecelmqchyeieldp...sadasda
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    // Y flows pa actualizar estados, YEY
    private val _status = MutableStateFlow(ZoneStatus())
    val status: StateFlow<ZoneStatus> = _status.asStateFlow()

    fun isTracking() : Boolean {
        return tracking
    }

    fun resetAnchor() {
        yPos = 0f
        xPos = 0f
        currentAzimuth = 0f
        currentAltitudeDelta = 0f
        baselinePressureHpa = null
    }

    fun startTracking() {
        resetAnchor()
        acelerometer?.let {
            // Recibe respuestas tan rapido como pueda, que tiene sentido para los pasos
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        rotationSensor?.let {
            // Game es menos que fastest, simplemente
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
        }
        pressureSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        tracking = true
    }
    fun stopTracking() {
        sensorManager.unregisterListener(this)
        _status.value = ZoneStatus()
        tracking = false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
    override fun onSensorChanged(event: SensorEvent?) {
        when( event?.sensor?.type ) {

            // Cada vez que detectes un paso:
            Sensor.TYPE_ACCELEROMETER -> {
                val magnitude = sqrt(
                    event.values[0].pow(2) + event.values[1].pow(2) + event.values[2].pow(2)
                )

                val currentTime = System.currentTimeMillis()
                val time = (currentTime - lastStepTime)
                Log.d("MAGNITUDE", magnitude.toString())
                if ( magnitude > stepTresholdMin && magnitude < stepTresholdMax && time > StepTimeMin)
                {
                    xPos += avgStepLength * cos(currentAzimuth)
                    yPos += avgStepLength * sin(currentAzimuth)
                    emitState()
                    lastStepTime = currentTime
                }
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

                // 0 => Azimuth, 1 => Pitch, 2 => Roll
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                currentAzimuth = orientationAngles[0]
                emitState()
            }

            // Use presion atmosferica para estimar altura, como? haciendolo
            // TODO: Entender ESTO
            Sensor.TYPE_PRESSURE -> {
                val currentHpa = event.values[0]
                val baseline = baselinePressureHpa ?: currentHpa.also { baselinePressureHpa = it }
                // Convert hPa difference into approximate meters
                currentAltitudeDelta = SensorManager.getAltitude(
                    SensorManager.PRESSURE_STANDARD_ATMOSPHERE,
                    currentHpa
                ) - SensorManager.getAltitude(
                    SensorManager.PRESSURE_STANDARD_ATMOSPHERE,
                    baseline
                )
                emitState()
            }
        }
    }

    private fun emitState() {
        val distance = hypot(xPos, yPos)
        _status.value = ZoneStatus(
            xPos = xPos,
            yPos = yPos,
            distanceFromCenterMeters = distance,
            altitudeChangeMeters = currentAltitudeDelta
        )
    }
}