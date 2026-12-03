package com.example.seguver.PDRTracker

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

class Tracker(
    context: Context,
    private val maxDistanceMeters: Float = 0f,
    private val maxHeightShiftMeters: Float = 0f,
) : SensorEventListener {

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    // Distancia promedio por paso en metros
    private val avgStepLength: Float = 0.72f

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

    // Detección de pasos por acelerómetro (Algoritmo estricto por rango y tiempo)
    private var filteredAcc: Float = 0f
    private var lastStepTimestampMs: Long = 0L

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
        filteredAcc = 0f
        lastStepTimestampMs = 0L
        _status.value = ZoneStatus()
    }

    fun startTracking() {
        resetAnchor()

        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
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
            Sensor.TYPE_ACCELEROMETER -> {
                processAccelerometerStep(event)
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                processRotationVector(event)
            }

            Sensor.TYPE_PRESSURE -> {
                processPressure(event)
            }
        }
    }

    private fun processAccelerometerStep(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val rawMagnitude = sqrt((x * x) + (y * y) + (z * z))

        // Aceleración dinámica (sustraer la gravedad estándar de 9.81 m/s²)
        val dynamicAcc = rawMagnitude - SensorManager.GRAVITY_EARTH

        // Filtro EMA para la magnitud dinámica
        filteredAcc = ACCEL_EMA_ALPHA * dynamicAcc + (1f - ACCEL_EMA_ALPHA) * filteredAcc

        val eventTimeMs = event.timestamp / 1_000_000L
        val timeSinceLastStep = eventTimeMs - lastStepTimestampMs

        // Detección estricta: la aceleración dinámica debe estar acotada dentro del rango de caminata
        // [STEP_THRESHOLD_MIN, STEP_THRESHOLD_MAX] y cumplir con el tiempo mínimo refractario
        if (filteredAcc in STEP_THRESHOLD_MIN..STEP_THRESHOLD_MAX && timeSinceLastStep >= MIN_STEP_INTERVAL_MS) {
            lastStepTimestampMs = eventTimeMs
            onStepDetected()
        }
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
        xPos += avgStepLength * sin(azimuth)
        yPos += avgStepLength * cos(azimuth)
        emitState()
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
        private const val STEP_THRESHOLD_MIN = 1.4f

        // Aceleración dinámica máxima permitida para descartar sacudidas o caídas bruscas (en m/s²)
        private const val STEP_THRESHOLD_MAX = 5.0f

        // Intervalo mínimo entre pasos en milisegundos (evita contar dos veces el mismo paso)
        private const val MIN_STEP_INTERVAL_MS = 450L

        // Factor de suavizado EMA para la magnitud de aceleración
        private const val ACCEL_EMA_ALPHA = 0.3f

        // Factor de suavizado EMA para el azimut (rumbo)
        private const val AZIMUTH_EMA_ALPHA = 0.2f

        // Factor de suavizado EMA para la presión barométrica
        private const val PRESSURE_EMA_ALPHA = 0.05f

        // Umbral de cambio mínimo de altitud para emitir estado
        private const val ALTITUDE_CHANGE_THRESHOLD_M = 0.05f
    }
}
