package com.example.seguver.ui.camara

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.ColorRoi
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.procesamiento.ElementoEvaluado
import com.example.seguver.procesamiento.LuzPiloto
import com.example.seguver.procesamiento.Obstruccion
import com.example.seguver.procesamiento.Senalizacion
import com.example.seguver.procesamiento.Umbrales

/** Un cuadro de la cámara ya pasado por el modelo y por las validaciones. */
data class CuadroAnalizado(val foto: Bitmap, val elementos: List<ElementoEvaluado>, val msInferencia: Long)

/** No cierra la imagen: quien llama la abre con `use`, para que se cierre aunque esto falle. */
fun DetectorYolo.analizarCuadro(imagen: ImageProxy): CuadroAnalizado {
    val foto = imagen.toBitmap().rotada(imagen.imageInfo.rotationDegrees)
    val inicio = SystemClock.elapsedRealtime()
    val detecciones = detectar(foto)
    val ms = SystemClock.elapsedRealtime() - inicio
    return CuadroAnalizado(foto, evaluar(foto, detecciones), ms)
}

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

/**
 * El sensor entrega el cuadro acostado; se rota para que el modelo lo vea como lo ve el usuario.
 * Sin esto, ancho y alto quedan invertidos y la proporción del gabinete sale mal.
 */
private fun Bitmap.rotada(grados: Int): Bitmap {
    if (grados == 0) return this
    val matriz = Matrix().apply { postRotate(grados.toFloat()) }
    val rotada = Bitmap.createBitmap(this, 0, 0, width, height, matriz, true)
    recycle()
    return rotada
}
