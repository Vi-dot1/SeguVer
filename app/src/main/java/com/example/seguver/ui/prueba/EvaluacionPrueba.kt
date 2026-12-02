package com.example.seguver.ui.prueba

import android.graphics.Bitmap
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.ColorRoi
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.procesamiento.LuzPiloto
import com.example.seguver.procesamiento.Obstruccion
import com.example.seguver.procesamiento.Senalizacion
import com.example.seguver.procesamiento.Umbrales

/** Lo que la pantalla de prueba muestra sobre cada detección. Los null son validaciones que no aplican a esa clase. */
data class ElementoPrueba(
    val deteccion: Deteccion,
    val visibilidad: Double?,
    val obstruido: Boolean,
    val fraccionPiloto: Double?,
    val pilotoEncendido: Boolean?,
    val senalizado: Boolean?,
)

/** Una foto analizada: se guarda para poder congelarla en pantalla y leer los números con calma. */
data class ResultadoPrueba(
    val foto: Bitmap,
    val elementos: List<ElementoPrueba>,
    val msInferencia: Long,
)

/**
 * Aplica a cada detección las validaciones de procesamiento: obstrucción a los equipos (clases con categoría),
 * piloto a las luces y señalización superior a extintores y puertas de salida.
 */
fun evaluar(foto: Bitmap, detecciones: List<Deteccion>): List<ElementoPrueba> = detecciones.map { d ->
    val esperadas = Obstruccion.propsEsperadas(d.clase)
    val visibilidad = if (esperadas.isEmpty()) null else Obstruccion.mejorVisibilidad(d.recuadro, esperadas)
    val piloto = if (d.clase == ClaseDeteccion.LUZ_EMERGENCIA) {
        ColorRoi.medir(foto, d.recuadro, Umbrales.PILOTO_HSV_MIN, Umbrales.PILOTO_HSV_MAX)
    } else {
        null
    }
    ElementoPrueba(
        deteccion = d,
        visibilidad = visibilidad,
        obstruido = d.clase.categoria != null && Obstruccion.estaObstruidoEnCaptura(d, detecciones),
        fraccionPiloto = piloto?.fraccionEnRango,
        pilotoEncendido = piloto?.let { LuzPiloto.estaEncendida(it) },
        senalizado = Senalizacion.estaSenalizado(d, detecciones),
    )
}
