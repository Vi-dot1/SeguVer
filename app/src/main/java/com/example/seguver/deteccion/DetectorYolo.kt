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

/**
 * Ejecuta el modelo YOLOv8 exportado a ONNX con el módulo DNN de OpenCV.
 * Crear una sola vez (cargar el modelo es lento) y llamar a [detectar] fuera del hilo principal.
 *
 * Necesita en assets/modelo/:
 * - seguver.onnx: `yolo export model=best.pt format=onnx imgsz=512 opset=12 simplify=True dynamic=False`
 * - etiquetas.txt: un nombre por línea, en el orden de `names` de data.yaml, escrito como en [ClaseDeteccion].
 */
class DetectorYolo(context: Context) {

    private val red: Net = Dnn.readNetFromONNX(copiarAsset(context, RUTA_MODELO).absolutePath)

    // null = etiqueta que no existe en el enum: esa detección se descarta (AGENTS.md §4).
    private val clases: List<ClaseDeteccion?> =
        context.assets.open(RUTA_ETIQUETAS).bufferedReader().readLines()
            .filter { it.isNotBlank() }
            .map { nombre -> ClaseDeteccion.entries.firstOrNull { it.name == nombre.trim() } }

    fun detectar(bitmap: Bitmap): List<Deteccion> {
        val lado = Umbrales.TAMANO_ENTRADA.toDouble()
        val rgb = bitmap.aMatRgb()
        // Escala los píxeles a 0..1 y estira la imagen a lado x lado. swapRB=false porque rgb ya está en RGB.
        val blob = Dnn.blobFromImage(rgb, 1.0 / 255, Size(lado, lado), Scalar(0.0, 0.0, 0.0), false, false)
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

    /**
     * La salida de YOLOv8 tiene forma [1, 4 + nc, N]: para cada ancla a, los campos cx, cy, w, h
     * (en píxeles de la entrada) y luego un puntaje por clase. No hay "objectness": la confianza es
     * el puntaje más alto. Los datos van campo por campo, así que el campo c del ancla a es datos[c * N + a].
     */
    private fun leerSalida(salida: Mat, escalaX: Double, escalaY: Double): List<Deteccion> {
        val campos = salida.size(1)
        val anclas = salida.size(2)
        val datos = FloatArray(campos * anclas)
        val plano = salida.reshape(1, campos)
        plano.get(0, 0, datos)
        plano.release()

        val recuadros = mutableListOf<Rect2d>()
        val puntajes = mutableListOf<Float>()
        val indicesClase = mutableListOf<Int>()

        for (a in 0 until anclas) {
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
            // De píxeles de la entrada (lado x lado) a píxeles de la foto original.
            val recuadro = Recuadro(
                x1 = r.x * escalaX,
                y1 = r.y * escalaY,
                x2 = (r.x + r.width) * escalaX,
                y2 = (r.y + r.height) * escalaY,
            )
            Deteccion(clase, puntajes[i], recuadro)
        }
    }

    /** Índice y puntaje de la clase con mayor puntaje para el ancla [a]. */
    private fun mejorClase(datos: FloatArray, campos: Int, anclas: Int, a: Int): Pair<Int, Float> {
        var mejor = 0
        var puntaje = datos[4 * anclas + a]
        for (c in 1 until campos - 4) {
            val p = datos[(4 + c) * anclas + a]
            if (p > puntaje) {
                puntaje = p
                mejor = c
            }
        }
        return mejor to puntaje
    }

    /**
     * NMS por clase (NMSBoxesBatched), no global: con el global, una caja delante de un extintor
     * podría suprimir al extintor, y la obstrucción necesita ver ambos.
     */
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

        /**
         * readNetFromONNX necesita una ruta de archivo y los assets no la tienen: se copia una vez a filesDir.
         * No sobrescribe: al cambiar el .onnx, desinstalar la app o usar otro nombre de archivo.
         */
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
