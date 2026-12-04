package com.example.seguver.procesamiento

/**
 * Todos los valores límite de la app, en un solo lugar
 * Cada uno tiene su fila y su justificación en docs/matriz-umbrales.md.
 */
object Umbrales {
    // Confianza mínima para aceptar una detección
    const val CONFIANZA_MIN = 0.5f

    // Solape a partir del cual dos recuadros de la misma clase son el mismo objeto
    const val NMS_IOU = 0.45f

    // Tamaño de entrada del modelo
    const val TAMANO_ENTRADA = 512

    // Tolerancia geométrica: por debajo de 65 % visible se considera obstruido
    const val VISIBILIDAD_MIN = 0.65

    // Proporción ancho/alto del gabinete BIE de frente, en sus dos formatos: medianas de 220 etiquetados
    // (164 verticales con la manguera enrollada, 56 horizontales con la manguera plegada)
    const val PROP_ESPERADA_BIE_VERTICAL = 0.55
    const val PROP_ESPERADA_BIE_HORIZONTAL = 1.63

    // Proporción ancho/alto del gabinete de extintor de frente: mediana de 42 etiquetados (cuartiles 0.44 a 0.53)
    const val PROP_ESPERADA_EXTINTOR = 0.48

    // Proporción ancho/alto del pulsador de frente: mediana de 269 etiquetados (cuartiles 0.56 a 0.74)
    const val PROP_ESPERADA_PULSADOR = 0.66

    // Parte del equipo que un obstáculo puede tapar antes de considerarlo obstruido. Provisional: sin medir
    const val FRACCION_CUBIERTA_MAX = 0.25

    // Señalización: espacio máximo entre la señal y el equipo de abajo, en alturas del equipo. Provisional: sin medir
    const val SENAL_DISTANCIA_MAX = 1.0

    // Señalización: cuánto puede correrse el centro de la señal del centro del equipo, en anchos del equipo. Provisional: sin medir
    const val SENAL_DESVIO_MAX = 0.5

    // Señalización: la señal también cuenta si está sobre la parte superior del propio equipo (el letrero pegado
    // a la puerta de salida), hasta esta fracción de su altura. Provisional: visto en las fotos del 01-12
    const val SENAL_DENTRO_MAX = 0.25

    // Rango HSV del piloto verde (en OpenCV H va de 0 a 179). Provisional: sin medir
    val PILOTO_HSV_MIN = doubleArrayOf(40.0, 80.0, 150.0)
    val PILOTO_HSV_MAX = doubleArrayOf(85.0, 255.0, 255.0)

    // Fracción del recuadro de la luz con color de piloto para considerarlo encendido. El LED es un punto: encendido
    // da ~0.006 (foto del 03-12, a varias distancias) y las 119 luces apagadas del dataset dan 0.0 (matriz de umbrales).
    const val PILOTO_FRACCION_MIN = 0.001

    // PDR: metros desde donde empezó la inspección a partir de los cuales se avisa que se salió del punto. Para encuadrar
    // un equipo se camina 2–3 m; 8 m deja margen al error acumulado del PDR. Provisional: sin medir
    const val PDR_DISTANCIA_MAX = 8f

    // PDR: cambio de altura del barómetro que se toma como otro piso. Un piso del campus mide ~3 m y el barómetro
    // oscila ~0.5 m con el teléfono quieto. Provisional: sin medir
    const val PDR_ALTURA_MAX = 2f
}
