package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Recuadro

/**
 * Obstrucción por proporción: si algo tapa parte del equipo, YOLO ajusta el recuadro a lo visible
 * y su proporción ancho/alto se aleja de la del equipo completo.
 */
object Obstruccion {

    /** ancho/alto del equipo completo y de frente, o null si la clase no se valida por proporción. */
    fun propEsperada(clase: ClaseDeteccion): Double? = when (clase) {
        ClaseDeteccion.EXTINTOR -> Umbrales.PROP_ESPERADA_EXTINTOR
        else -> null
    }

    /** Prop(A) = ancho / largo (nota de la matriz de umbrales del proyecto). */
    fun proporcion(r: Recuadro): Double = r.ancho / r.alto

    /** TL = (Prop_esperado − Prop_obtenido) / Prop_esperado. Es el valor de deteccion_modelo.desviacion_tl. */
    fun desviacionTl(obtenida: Double, esperada: Double): Double = (esperada - obtenida) / esperada

    /**
     * Fracción visible, entre 0 y 1. Se usa min/max porque la proporción se mueve en sentido contrario
     * según qué se tape: tapar un costado la baja y tapar abajo la sube. Ambos casos deben contar.
     */
    fun visibilidad(obtenida: Double, esperada: Double): Double =
        minOf(obtenida, esperada) / maxOf(obtenida, esperada)

    fun estaObstruido(r: Recuadro, propEsperada: Double): Boolean =
        visibilidad(proporcion(r), propEsperada) < Umbrales.VISIBILIDAD_MIN
}
