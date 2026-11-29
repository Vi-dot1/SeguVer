package com.example.seguver.deteccion

import android.content.Context
import android.graphics.Bitmap
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.procesamiento.Umbrales
import org.opencv.core.Mat
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfRect2d
import org.opencv.core.Rect2d
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import java.io.File


class DetectorYolo(context: Context) {

    private val red: Net = Dnn.readNetFromONNX(copiarAsset(context, RUTA_MODELO).absolutePath)
    // null = etiqueta que no existe en el enum: esa detección se descarta.
    private val clases: List<ClaseDeteccion?> =
        context.assets.open(RUTA_ETIQUETAS).bufferedReader().readLines()
            .filter { it.isNotBlank() }
            .map { nombre -> ClaseDeteccion.entries.firstOrNull { it.name == nombre.trim() } }

    fun detectar(bitmap: Bitmap): List<Deteccion> {
        val lado = Umbrales.TAMANO_ENTRADA.toDouble()
        val rgb = bitmap.aMatRgb()

        val blob = Dnn.blobFromImage(rgb, 1.0 / 255, Size(lado, lado),
            Scalar(0.0, 0.0, 0.0), false, false)
        rgb.release()

        try {
            red.setInput(blob)
            val salida = red.forward()
            try {
                return leerSalida(salida, escalaX = bitmap.width / lado, escalaY = bitmap.height / lado)
            } finally {
                salida.release()
            }
        } finally {
            blob.release()
        }
    }

    private fun leerSalida(salida: Mat, escalaX: Double, escalaY: Double): List<Deteccion> {
        // 0: Cuantas fotos se procesaron, siempre es 1
        val campos = salida.size(1) //1: Cuantos campos hay(ancho,alto, es un exintor?, es una señal de exintor..etc)
        val anclas = salida.size(2) //2: Cuantas columnas (candidatos posibles sobre que es la foto)

        val datos = FloatArray(campos * anclas)
        val plano = salida.reshape(1, campos)
        plano.get(0, 0, datos)
        plano.release()

        val recuadros = mutableListOf<Rect2d>()
        val puntajes = mutableListOf<Float>()
        val indicesClase = mutableListOf<Int>()

        for (a in 0 until anclas) {

            //Primero obtiene el puntuaje sobre que puede ser antes de calcular las medidas del objeto(0.91,0.5...)
            val (clase, puntaje) = mejorClase(datos, campos, anclas, a)
            if (puntaje < Umbrales.CONFIANZA_MIN) continue
            val cx = datos[0 * anclas + a]
            val cy = datos[1 * anclas + a]
            val w = datos[2 * anclas + a]
            val h = datos[3 * anclas + a]
            recuadros += Rect2d((cx - w / 2).toDouble(), (cy - h / 2).toDouble(), w.toDouble(), h.toDouble())
            puntajes += puntaje
            indicesClase += clase
        }
        if (recuadros.isEmpty()) return emptyList()

        return nmsPorClase(recuadros, puntajes, indicesClase).mapNotNull { i ->
            val clase = clases.getOrNull(indicesClase[i]) ?: return@mapNotNull null
            val r = recuadros[i]
            val recuadro = Recuadro(
                x1 = r.x * escalaX,
                y1 = r.y * escalaY,
                x2 = (r.x + r.width) * escalaX,
                y2 = (r.y + r.height) * escalaY,
            )
            Deteccion(clase, puntajes[i], recuadro)
        }
    }

    private fun mejorClase(datos: FloatArray, campos: Int, anclas: Int, a: Int): Pair<Int, Float> {
        var mejor = 0
        var puntaje = datos[4 * anclas + a]

        for (c in 1 until campos - 4) {
            //Empiez a contar desde el campo 4 porque ahi es donde empiezan los tipos (Extintor,BIE..etc)
            val nuevo_putuaje = datos[(4 + c) * anclas + a]
            if (nuevo_putuaje > puntaje) {
                puntaje = nuevo_putuaje
                mejor = c
            }
        }
        return mejor to puntaje
    }


    private fun nmsPorClase(recuadros: List<Rect2d>, puntajes: List<Float>, clases: List<Int>): List<Int> {
        val matRecuadros = MatOfRect2d(*recuadros.toTypedArray())
        val matPuntajes = MatOfFloat(*puntajes.toFloatArray())
        val matClases = MatOfInt(*clases.toIntArray())
        val indices = MatOfInt()
        try {
            Dnn.NMSBoxesBatched(
                matRecuadros, matPuntajes, matClases, Umbrales.CONFIANZA_MIN, Umbrales.NMS_IOU, indices,
            )
            return indices.toArray().toList()
        } finally {
            matRecuadros.release()
            matPuntajes.release()
            matClases.release()
            indices.release()
        }
    }

    private companion object {
        const val RUTA_MODELO = "modelo/seguver.onnx"
        const val RUTA_ETIQUETAS = "modelo/etiquetas.txt"

        fun copiarAsset(context: Context, ruta: String): File {
            val destino = File(context.filesDir, ruta)
            if (!destino.exists()) {
                destino.parentFile?.mkdirs()
                context.assets.open(ruta).use { entrada -> destino.outputStream().use { entrada.copyTo(it) } }
            }
            return destino
        }
    }
}
