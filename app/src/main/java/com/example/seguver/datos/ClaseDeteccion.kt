package com.example.seguver.datos

import org.json.JSONObject

/**
 * Clases del modelo assets/modelo/FireDetectorV4.onnx, en el orden de su data.yaml (Roboflow las ordena
 * alfabéticamente por su nombre en el dataset, entre paréntesis).
 * Si cambia el modelo, cambian este enum y assets/modelo/etiquetas.txt en el mismo commit.
 * categoria = null: no es inventario del enunciado, pero lo usan las reglas (señalización, obstrucción).
 */
enum class ClaseDeteccion(val categoria: Categoria?, val esObstaculo: Boolean = false) {
    BIE(Categoria.BIE), // (Manguera de Incendio) el gabinete con la manguera
    LUZ_EMERGENCIA(Categoria.LUZ_EMERGENCIA), // (Emergency Lights)
    PULSADOR(Categoria.ALARMA), // (Pulsador De Emerencia)
    EXTINTOR(Categoria.EXTINTOR), // (Extintor) el gabinete con el extintor adentro
    PUERTA_SALIDA(Categoria.SALIDA), // (Puerta Salida)
    DETECTOR_HUMO(null), // (Detector de humo) el enunciado no lo pide como inventario
    LETRERO_SALIDA(null), // (Letrero Salida) letrero verde de evacuación
    SENAL_EQUIPO(null), // (Letrero de equipamiento) letrero rojo sobre un equipo: «EXTINTOR», «ALARMA»…
    OBSTACULO(null, esObstaculo = true), // (Obstaculo) cualquier cosa que tape un equipo o una salida
}

