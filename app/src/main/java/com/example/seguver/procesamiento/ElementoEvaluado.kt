package com.example.seguver.procesamiento

import com.example.seguver.deteccion.Deteccion

/** Una detección con sus validaciones de procesamiento. Los null son validaciones que no aplican a esa clase. */
data class ElementoEvaluado(
    val deteccion: Deteccion,
    val visibilidad: Double?,
    val obstruido: Boolean,
    val fraccionPiloto: Double?,
    val pilotoEncendido: Boolean?,
    val senalizado: Boolean?,
) {
    /** Alguna validación falló. Define el color rojo del recuadro en la cámara y en el informe. */
    val incumple: Boolean get() = obstruido || pilotoEncendido == false || senalizado == false
}
