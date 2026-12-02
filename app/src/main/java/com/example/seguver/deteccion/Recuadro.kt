package com.example.seguver.deteccion

import com.example.seguver.datos.ClaseDeteccion

/**
 * Recuadro en píxeles de la foto original.
 * No normalizado: la proporción ancho/alto debe ser la real.
 */
data class Recuadro(val x1: Double, val y1: Double, val x2: Double, val y2: Double) {
    val ancho get() = x2 - x1
    val alto get() = y2 - y1
}

data class Deteccion(val clase: ClaseDeteccion, val confianza: Float, val recuadro: Recuadro)
