package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro

/**
 * Obstrucción por proporción: si algo tapa parte del equipo, YOLO ajusta el recuadro a lo visible
 * y su proporción ancho/alto se aleja de la del equipo completo.
 */
object Obstruccion {

    // ancho/alto del equipo completo y de frente, uno por cada formato que hay en el campus;
    // lista vacía si la clase no se valida por proporción. El BIE viene en dos formatos: vertical y horizontal.
    fun propsEsperadas(clase: ClaseDeteccion): List<Double> = when (clase) {
        ClaseDeteccion.BIE -> listOf(Umbrales.PROP_ESPERADA_BIE_VERTICAL, Umbrales.PROP_ESPERADA_BIE_HORIZONTAL)
        ClaseDeteccion.EXTINTOR -> listOf(Umbrales.PROP_ESPERADA_EXTINTOR)
        ClaseDeteccion.PULSADOR -> listOf(Umbrales.PROP_ESPERADA_PULSADOR)
        else -> emptyList()
    }
    fun proporcion(r: Recuadro): Double = r.ancho / r.alto

    fun desviacionTl(obtenida: Double, esperada: Double): Double = (esperada - obtenida) / esperada

    fun visibilidad(obtenida: Double, esperada: Double): Double =
        minOf(obtenida, esperada) / maxOf(obtenida, esperada)

    fun estaObstruido(r: Recuadro, propEsperada: Double): Boolean =
        visibilidad(proporcion(r), propEsperada) < Umbrales.VISIBILIDAD_MIN

    /** La visibilidad contra el formato que mejor calza (el gabinete se compara con su propio formato). */
    fun mejorVisibilidad(r: Recuadro, esperadas: List<Double>): Double =
        esperadas.maxOf { visibilidad(proporcion(r), it) }

    fun interseccion(a: Recuadro, b: Recuadro): Double{
        val ix1 = maxOf(a.x1, b.x1)
        val iy1 = maxOf(a.y1, b.y1)
        val ix2 = minOf(a.x2, b.x2)
        val iy2 = minOf(a.y2, b.y2)

        val ancho = maxOf(0.0, ix2 - ix1)
        val alto = maxOf(0.0, iy2 - iy1)

        return ancho * alto
    }

    fun iou(a: Recuadro, b: Recuadro): Double{
        val areaA = a.ancho * a.alto
        val areaB = b.ancho * b.alto

        val interseccion = interseccion(a,b)
        val union = areaA + areaB - interseccion

        return  interseccion/union
    }

    fun fraccionCubierta(equipo: Recuadro, obstaculo: Recuadro): Double{
        return interseccion(equipo, obstaculo) / (equipo.ancho * equipo.alto)
    }

    fun mayorFraccionCubierta(equipo: Recuadro, obstaculos: List<Recuadro>): Double
    {
       return obstaculos.map { fraccionCubierta(equipo, it) }
            .maxOrNull()?: 0.0
    }

    fun estaTapadoPorObstaculo(equipo: Recuadro, obstaculos: List<Recuadro>): Boolean
    {
        return (mayorFraccionCubierta(equipo, obstaculos) > Umbrales.FRACCION_CUBIERTA_MAX)

    }

    /**
     * Junta los dos métodos: el equipo está obstruido si su recuadro salió recortado (proporción)
     * o si un obstáculo detectado lo tapa. Las clases sin proporción esperada solo usan el segundo.
     */
    fun estaObstruidoEnCaptura(equipo: Deteccion, detecciones: List<Deteccion>): Boolean {
        val esperadas = propsEsperadas(equipo.clase)
        val recortado = esperadas.isNotEmpty() && mejorVisibilidad(equipo.recuadro, esperadas) < Umbrales.VISIBILIDAD_MIN
        val obstaculos = detecciones.filter { it.clase.esObstaculo }.map { it.recuadro }
        return recortado || estaTapadoPorObstaculo(equipo.recuadro, obstaculos)
    }
}
