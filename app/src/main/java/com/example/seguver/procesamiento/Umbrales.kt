package com.example.seguver.procesamiento

/**
 * Todos los valores límite de la app, en un solo lugar (AGENTS.md §3).
 * Cada uno tiene su fila y su justificación en docs/matriz-umbrales.md.
 */
object Umbrales {

    // --- Detección (YOLOv8) ---

    // Fila "Rango de Confianza": 50 % detecta en ángulos no ideales y es el estándar habitual.
    const val CONFIANZA_MIN = 0.5f

    // IoU a partir del cual dos recuadros de la MISMA clase son el mismo objeto (valor por defecto de Ultralytics).
    const val NMS_IOU = 0.45f

    // Lado de la entrada del modelo: igual al imgsz del entrenamiento (dataset 512x512).
    // Bitácora "Modelo YOLOv8 en OpenCV": con 448x256 fallaba.
    const val TAMANO_ENTRADA = 512

    // --- Obstrucción por proporción ---

    // Fila "Tolerancia Geométrica": por debajo de 65 % visible se considera obstruido.
    const val VISIBILIDAD_MIN = 0.65

    // ancho/alto de un extintor completo visto de frente. Valor provisional (extintor típico de 6 kg):
    // reemplazar por el promedio medido en fotos frontales del dataset y anotarlo en la matriz.
    const val PROP_ESPERADA_EXTINTOR = 0.35

    // --- Obstrucción por intersección de áreas ---

    // Parte del equipo que un obstáculo puede tapar antes de considerarlo obstruido. Provisional:
    // ajustar con capturas del campus y anotarlo en la matriz. Se usa intersección / área del equipo
    // y no IoU, porque un obstáculo grande sobre un equipo chico da IoU bajo aunque lo tape entero.
    const val FRACCION_CUBIERTA_MAX = 0.25

    // --- Luz piloto (HSV) ---

    // En OpenCV, H va de 0 a 179 (no 0 a 360) y S, V de 0 a 255. Rango provisional para un piloto verde:
    // ajustar con capturas reales del piloto encendido y apagado.
    val PILOTO_HSV_MIN = doubleArrayOf(40.0, 80.0, 150.0)
    val PILOTO_HSV_MAX = doubleArrayOf(85.0, 255.0, 255.0)

    // Fracción de la ROI que debe caer en el rango para considerar el piloto encendido. Provisional.
    const val PILOTO_FRACCION_MIN = 0.05
}
