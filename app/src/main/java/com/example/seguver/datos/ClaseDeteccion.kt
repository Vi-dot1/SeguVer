package com.example.seguver.datos

/**
 * Clases del modelo assets/modelo/FireDetectorV2.onnx, en el orden de su data.yaml:
 * 0 'Emergency Lights', 1 'Manguera de Incendio', 2 'Pulsador De Emerencia'.
 * Si cambia el modelo, cambian este enum y assets/modelo/etiquetas.txt en el mismo commit.
 * esObstaculo: el modelo actual no tiene clases de obstáculo, así que ninguna lo es todavía.
 */
enum class ClaseDeteccion(val categoria: Categoria?, val esObstaculo: Boolean = false) {
    LUZ_EMERGENCIA(Categoria.LUZ_EMERGENCIA),
    BIE(Categoria.BIE),
    PULSADOR(Categoria.ALARMA),
}
