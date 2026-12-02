package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import kotlin.math.abs

/**
 * Señalización superior (enunciado, categorías a y e): el extintor debe tener su letrero encima
 * y la puerta de salida su letrero de evacuación. Es una regla geométrica sobre los recuadros.
 */
object Senalizacion {

    /** Qué señal le corresponde a cada equipo, o null si el enunciado no la pide. */
    fun senalDe(clase: ClaseDeteccion): ClaseDeteccion? = when (clase) {
        ClaseDeteccion.EXTINTOR -> ClaseDeteccion.SENAL_EQUIPO
        ClaseDeteccion.PUERTA_SALIDA -> ClaseDeteccion.LETRERO_SALIDA
        else -> null
    }

    /**
     * La señal está encima del equipo si su centro queda por arriba del borde superior del equipo (o sobre su
     * parte superior, hasta SENAL_DENTRO_MAX de su altura, como el letrero pegado a la puerta), no más lejos que
     * SENAL_DISTANCIA_MAX alturas, y centrada dentro de SENAL_DESVIO_MAX anchos.
     * En la imagen, y crece hacia abajo: "arriba" es un y menor.
     */
    fun estaEncima(senal: Recuadro, equipo: Recuadro): Boolean {
        val centroSenalY = (senal.y1 + senal.y2) / 2
        val separacion = equipo.y1 - senal.y2
        val limiteInferior = equipo.y1 + Umbrales.SENAL_DENTRO_MAX * equipo.alto
        val arriba = centroSenalY < limiteInferior && separacion <= Umbrales.SENAL_DISTANCIA_MAX * equipo.alto
        val desvio = abs((senal.x1 + senal.x2) / 2 - (equipo.x1 + equipo.x2) / 2)
        val centrada = desvio <= Umbrales.SENAL_DESVIO_MAX * equipo.ancho
        return arriba && centrada
    }

    /** null si la clase no necesita señal; si la necesita, si en la captura hay una encima. */
    fun estaSenalizado(equipo: Deteccion, detecciones: List<Deteccion>): Boolean? {
        val senal = senalDe(equipo.clase) ?: return null
        return detecciones.any { it.clase == senal && estaEncima(it.recuadro, equipo.recuadro) }
    }
}
