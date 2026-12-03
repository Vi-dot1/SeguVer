package com.example.seguver.PDRTracker


import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class Tracker(
    context: Context,
    private val maxDistanceMeters: Float = 0f,
    private val maxHeightShiftMeters: Float = 0f,
) : SensorEventListener {

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val stepDetector: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    // Estado de posicionamiento
    private var xPos: Float = 0f
    private var yPos: Float = 0f
    private var tracking: Boolean = false

    // Azimut filtrado (rumbo)
    private var sinAzimuthEMA: Float = 0f
    private var cosAzimuthEMA: Float = 1f
    private var smoothedAzimuth: Float = 0f

    // Altitud barométrica filtrada
    private var baselinePressureHpa: Float? = null
    private var filteredPressureHpa: Float = 0f
    private var currentAltitudeDelta: Float = 0f

    // Calibracion de largo de paso por acelerómetro
    // (Modelo Weinberg)
    private var maxAccRegistered: Float = 0f
    private var minAccRegistered: Float = Float.MAX_VALUE

    // Matrices de rotación
    private val rotationMatrix = FloatArray(9)
    private val remappedRotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val _status = MutableStateFlow(ZoneStatus())
    val status: StateFlow<ZoneStatus> = _status.asStateFlow()

    fun isTracking(): Boolean = tracking

    fun resetAnchor() {
        yPos = 0f
        xPos = 0f
        sinAzimuthEMA = 0f
        cosAzimuthEMA = 1f
        smoothedAzimuth = 0f
        currentAltitudeDelta = 0f
        baselinePressureHpa = null
        filteredPressureHpa = 0f
        maxAccRegistered = 0f
        minAccRegistered = Float.MAX_VALUE
        _status.value = ZoneStatus()
    }

    fun startTracking() {
        resetAnchor()

        sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        pressureSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        tracking = true
    }

    fun stopTracking() {
        sensorManager.unregisterListener(this)
        resetAnchor()
        tracking = false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return

        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> {
                onStepDetected()
            }

            Sensor.TYPE_ACCELEROMETER -> {
                processAccelerometer(event)
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                processRotationVector(event)
            }

            Sensor.TYPE_PRESSURE -> {
                processPressure(event)
            }
        }
    }

    private fun processAccelerometer(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val rawMagnitude = sqrt(x*x + z*z + y*y)

        if( rawMagnitude > maxAccRegistered ) maxAccRegistered = rawMagnitude
        if( rawMagnitude < minAccRegistered ) minAccRegistered = rawMagnitude
    }

    /**
     * Obtiene la matriz de rotacion desde la lectura del sensor
     * y calcula los cambios al azimuth
     */
    private fun processRotationVector(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

        // Remapear coordenadas para dispositivo sostenido verticalmente de frente al usuario
        SensorManager.remapCoordinateSystem(
            rotationMatrix,
            SensorManager.AXIS_X,
            SensorManager.AXIS_Z, // Mapeamos el eje Z como el nuevo eje Y
            remappedRotationMatrix
        )
        SensorManager.getOrientation(remappedRotationMatrix, orientationAngles)

        val rawAzimuth = orientationAngles[0]

        // Suavizado EMA de componentes vectoriales para evitar saltos en ±pi
        sinAzimuthEMA = AZIMUTH_EMA_ALPHA * sin(rawAzimuth) + (1f - AZIMUTH_EMA_ALPHA) * sinAzimuthEMA
        cosAzimuthEMA = AZIMUTH_EMA_ALPHA * cos(rawAzimuth) + (1f - AZIMUTH_EMA_ALPHA) * cosAzimuthEMA
        smoothedAzimuth = atan2(sinAzimuthEMA, cosAzimuthEMA)
    }

    private fun processPressure(event: SensorEvent) {
        val currentHpa = event.values[0]
        val filteredHpa = if (filteredPressureHpa == 0f) {
            currentHpa.also { filteredPressureHpa = it }
        } else {
            (PRESSURE_EMA_ALPHA * currentHpa + (1f - PRESSURE_EMA_ALPHA) * filteredPressureHpa)
                .also { filteredPressureHpa = it }
        }

        val baseline = baselinePressureHpa ?: filteredHpa.also { baselinePressureHpa = it }

        val newAltitudeDelta = SensorManager.getAltitude(
            SensorManager.PRESSURE_STANDARD_ATMOSPHERE,
            filteredHpa
        ) - SensorManager.getAltitude(
            SensorManager.PRESSURE_STANDARD_ATMOSPHERE,
            baseline
        )

        // Actualizar solo cuando la altitud varíe de forma apreciable (> 0.05m)
        if (abs(newAltitudeDelta - currentAltitudeDelta) > ALTITUDE_CHANGE_THRESHOLD_M) {
            currentAltitudeDelta = newAltitudeDelta
            emitState()
        }
    }

    private fun onStepDetected() {
        val azimuth = smoothedAzimuth
        val StepLength = calculateStepLength()
        xPos += StepLength * sin(azimuth)
        yPos += StepLength * cos(azimuth)
        emitState()
    }

    fun calculateStepLength(): Float {
        // Obten la diferencia entre la aceleracion minima y maxima
        val delta: Float = ( maxAccRegistered - minAccRegistered ).coerceAtLeast(0.1f)
        val stepLength = (WEINBERG_K * delta.toDouble().pow(0.25)).toFloat()

        maxAccRegistered = 0f
        minAccRegistered = Float.MAX_VALUE
        return stepLength.coerceIn(0.6f, 1.2f)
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

    companion object {
        // Aceleración dinámica mínima requerida para considerar un paso (en m/s²)
        private const val WEINBERG_K = 0.5f

        // Factor de suavizado EMA para el azimut (rumbo)
        private const val AZIMUTH_EMA_ALPHA = 0.9f

        // Factor de suavizado EMA para la presión barométrica
        private const val PRESSURE_EMA_ALPHA = 0.05f

        // Umbral de cambio mínimo de altitud para emitir estado
        private const val ALTITUDE_CHANGE_THRESHOLD_M = 0.05f
    }
}
