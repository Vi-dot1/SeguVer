package com.example.seguver.ui.prueba

import android.graphics.Bitmap
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.ColorRoi
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.procesamiento.ElementoEvaluado
import com.example.seguver.procesamiento.LuzPiloto
import com.example.seguver.procesamiento.Obstruccion
import com.example.seguver.procesamiento.Senalizacion
import com.example.seguver.procesamiento.Umbrales

/** Una foto analizada: se guarda para poder congelarla en pantalla y leer los números con calma. */
data class ResultadoPrueba(
    val foto: Bitmap,
    val elementos: List<ElementoEvaluado>,
    val msInferencia: Long,
    val conciliacion: ResultadoConciliacion,
)

/**
 * Aplica a cada detección las validaciones de procesamiento: obstrucción a los equipos (clases con categoría),
 * piloto a las luces y señalización superior a extintores y puertas de salida.
 */
fun evaluar(foto: Bitmap, detecciones: List<Deteccion>): List<ElementoEvaluado> = detecciones.map { d ->
    val esperadas = Obstruccion.propsEsperadas(d.clase)
    val visibilidad = if (esperadas.isEmpty()) null else Obstruccion.mejorVisibilidad(d.recuadro, esperadas)
    val piloto = if (d.clase == ClaseDeteccion.LUZ_EMERGENCIA) {
        ColorRoi.medir(foto, d.recuadro, Umbrales.PILOTO_HSV_MIN, Umbrales.PILOTO_HSV_MAX)
    } else {
        null
    }
    ElementoEvaluado(
        deteccion = d,
        visibilidad = visibilidad,
        obstruido = d.clase.categoria != null && Obstruccion.estaObstruidoEnCaptura(d, detecciones),
        fraccionPiloto = piloto?.fraccionEnRango,
        pilotoEncendido = piloto?.let { LuzPiloto.estaEncendida(it) },
        senalizado = Senalizacion.estaSenalizado(d, detecciones),
    )
}
