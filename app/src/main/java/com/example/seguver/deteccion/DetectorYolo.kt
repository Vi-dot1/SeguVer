package com.example.seguver.deteccion

import android.content.Context
import android.graphics.Bitmap
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.procesamiento.Umbrales
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfRect2d
import org.opencv.core.Rect
import org.opencv.core.Rect2d
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import org.opencv.imgproc.Imgproc
import java.io.File


class DetectorYolo(context: Context) {

    private val red: Net = Dnn.readNetFromONNX(copiarAsset(context, RUTA_MODELO).absolutePath)

    // null = etiqueta que no existe en el enum: esa detección se descarta.

    private val clases: List<ClaseDeteccion?> =
        context.assets.open(RUTA_ETIQUETAS).bufferedReader().readLines()
            .filter { it.isNotBlank() }
            .map { nombre -> ClaseDeteccion.entries.firstOrNull { it.name == nombre.trim() } }

    /**
     * Metodo principal, recibe una imagen en forma de bitmap
     * y retorna una lista de detecciones
     */
    fun detectar(bitmap: Bitmap): List<Deteccion> {
        val lado = Umbrales.TAMANO_ENTRADA
        val encaje = if (ENTRADA_CON_BARRAS) {
            Encaje.conBarras(bitmap.width, bitmap.height, lado)
        } else {
            Encaje.estirado(bitmap.width, bitmap.height, lado)
        }
        val rgb = bitmap.aMatRgb()
        val entrada = prepararEntrada(rgb, encaje, lado)
        rgb.release()

        // La entrada ya mide lado por lado:
        // blobFromImage solo pasa los píxeles a 0..1. swapRB=false porque ya es RGB.
        val blob = Dnn.blobFromImage(
            entrada,
            1.0 / 255, Size(lado.toDouble(), lado.toDouble()),
            Scalar(0.0, 0.0, 0.0), false, false
        )
        entrada.release()

        /** NOTA:
         * 'finally' permite ejecutar un fragmento de codigo despues del try
         * esto nos permite limpiar la memoria de procesar la imagen despues
         * de retornar la funcion
         *
         * nmsPosClase usa la misma practica
        */
        try {
            // Carga y procesa la imagen
            red.setInput(blob)
            val salida = red.forward()

            // Retorna resultados
            try {
                return leerSalida(salida, encaje)
            } finally {
                salida.release()
            }
        } finally {
            blob.release()
        }
    }

    /**
     * La foto escalada según el encaje y puesta sobre un fondo gris de lado x lado (estirada, lo llena entero).
     * Quien la recibe la libera.
     */
    private fun prepararEntrada(rgb: Mat, encaje: Encaje, lado: Int): Mat {
        val chica = Mat()
        Imgproc.resize(rgb, chica, Size(encaje.anchoEscalado.toDouble(), encaje.altoEscalado.toDouble()))
        val lienzo = Mat(lado, lado, CvType.CV_8UC3, Scalar(GRIS_RELLENO, GRIS_RELLENO, GRIS_RELLENO))
        val destino = lienzo.submat(Rect(encaje.dx, encaje.dy, encaje.anchoEscalado, encaje.altoEscalado))
        chica.copyTo(destino)
        destino.release()
        chica.release()
        return lienzo
    }

    /**
     * Desgloza la matriz de salida de la red neuronal como una
     * lista de objetos Deteccion
     */
    private fun leerSalida(salida: Mat, encaje: Encaje): List<Deteccion> {

        // 0: Cuantas fotos se procesaron, para nuestro caso siempre es 1

        val campos = salida.size(1) // 1: Cuantos campos hay(ancho,alto, es un exintor?, es una señal de exintor..etc)
        val anclas = salida.size(2) // 2: Cuantas columnas (candidatos posibles sobre que es la foto)


        // Aplana los datos de la matriz a un array de datos
        val datos = FloatArray(campos * anclas)
        val plano = salida.reshape(1, campos)
        plano.get(0, 0, datos)
        plano.release()

        val recuadros = mutableListOf<Rect2d>()
        val puntajes = mutableListOf<Float>()
        val indicesClase = mutableListOf<Int>()

        for (a in 0 until anclas) {

            // Primero obtiene el puntuaje sobre que puede ser antes de calcular las medidas del objeto(0.91,0.5...)
            val (clase, puntaje) = mejorClase(datos, campos, anclas, a)

            if (puntaje < Umbrales.CONFIANZA_MIN) continue

            val cx = datos[0 * anclas + a] // Centro x
            val cy = datos[1 * anclas + a] // Centro y
            val w = datos[2 * anclas + a]  // Ancho de cuadro
            val h = datos[3 * anclas + a]  // Alto de cuadro

            recuadros += Rect2d((cx - w / 2).toDouble(), (cy - h / 2).toDouble(), w.toDouble(), h.toDouble())
            puntajes += puntaje
            indicesClase += clase
        }
        if (recuadros.isEmpty()) return emptyList()

        // Hacemos postprocesado del output
        // y procedemos a empacar los resultados en Objetos Deteccion
        return nmsPorClase(recuadros, puntajes, indicesClase).mapNotNull { i ->
            val clase = clases.getOrNull(indicesClase[i]) ?: return@mapNotNull null
            val r = recuadros[i]
            val recuadro = Recuadro(
                x1 = encaje.xAFoto(r.x),
                y1 = encaje.yAFoto(r.y),
                x2 = encaje.xAFoto(r.x + r.width),
                y2 = encaje.yAFoto(r.y + r.height),
            )
            Deteccion(clase, puntajes[i], recuadro)
        }
    }

    /**
     * Retorna el puntaje de la clase mas alta del a en el array datos
     * retornado como un Pair con la clase con mejor puntaje y el puntaje
     */
    private fun mejorClase(datos: FloatArray, campos: Int, anclas: Int, a: Int): Pair<Int, Float> {

        var clase = 0
        var puntaje = datos[4 * anclas + a]

        for (_clase in 1 until campos - 4) {

            //Empieza contar desde el campo 4 porque ahi es donde empiezan los tipos (Extintor,BIE..etc)
            val nuevo_putuaje = datos[(4 + _clase) * anclas + a]

            if (nuevo_putuaje > puntaje) {
                puntaje = nuevo_putuaje
                clase = _clase
            }
        }
        return Pair(clase, puntaje)
    }

    /**
     * Aplica NMS (Non-Maximum Supression) para limpiar el output
     *
     * Es normal que se detecten multiples veces el mismo objeto en una imagen
     * NMS elimina las detecciones similares o duplicadas de forma que cada objeto
     * se detecte una sola vez
     *
     * Devuelve una lista con los indices validos
     */
    private fun nmsPorClase(recuadros: List<Rect2d>, puntajes: List<Float>, clases: List<Int>): List<Int> {

        // Convertimos Listas de Kotlin a Matrices de OpenCV
        val matRecuadros = MatOfRect2d(*recuadros.toTypedArray())
        val matPuntajes = MatOfFloat(*puntajes.toFloatArray())
        val matClases = MatOfInt(*clases.toIntArray())

        val indices = MatOfInt()

        try {
            // OpenCV ya implementa NMS
            Dnn.NMSBoxesBatched(
                matRecuadros,
                matPuntajes,
                matClases,
                Umbrales.CONFIANZA_MIN,
                Umbrales.NMS_IOU, indices,
            )
            return indices.toArray().toList()
        } finally {
            matRecuadros.release()
            matPuntajes.release()
            matClases.release()
            indices.release()
        }
    }

    /**
     * Parametros estaticos de la clase, auxiliares
     */
    private companion object {
        // Nombre con versión: copiarAsset no sobrescribe, así que un modelo nuevo debe llamarse distinto.
        const val RUTA_MODELO = "modelo/FireDetectorV5.onnx"
        const val RUTA_ETIQUETAS = "modelo/etiquetas.txt"

        //
        // FireDetectorV5 (como V2, V3 y V4) se entrenó con Ultralytics, que rellena con barras sin deformar la foto (ver docs/modelo.md).
        // FireDetectorV1 se había entrenado estirado (Roboflow "Stretch") y usaba false.
        const val ENTRADA_CON_BARRAS = true

        // Gris de las barras de relleno: el mismo que usa Ultralytics al entrenar.
        const val GRIS_RELLENO = 114.0

        /**
         * Copia el asset a filesDir una sola vez (OpenCV lee el modelo desde una ruta de archivo, no desde assets).
         * Se escribe en un .tmp y se renombra al final: si Android mata la app a mitad de copiar los 100 MB, queda
         * el .tmp (que la próxima vez se pisa) y nunca un modelo cortado con el nombre bueno, que no cargaría jamás.
         */
        fun copiarAsset(context: Context, ruta: String): File {
            val destino = File(context.filesDir, ruta)
            if (destino.exists()) return destino
            destino.parentFile?.mkdirs()
            val temporal = File(destino.path + ".tmp")
            context.assets.open(ruta).use { entrada -> temporal.outputStream().use { entrada.copyTo(it) } }
            check(temporal.renameTo(destino)) { "No se pudo dejar listo $ruta" }
            borrarModelosViejos(destino)
            return destino
        }

        /** Las copias de modelos anteriores (FireDetectorV4.onnx…) quedaban para siempre al actualizar la app. */
        private fun borrarModelosViejos(actual: File) {
            actual.parentFile?.listFiles { f -> f.name.endsWith(".onnx") && f.name != actual.name }?.forEach { it.delete() }
        }
    }
}
