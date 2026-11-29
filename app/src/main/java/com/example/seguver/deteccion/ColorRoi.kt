package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

data class MedidaColor(val fraccionEnRango: Double, val brilloMedio: Double)

/** Mide qué parte de una región de la foto cae en un rango HSV. Quien llama decide qué rango y qué significa. */
object ColorRoi {

    /** Fraccion de pixeles de la mascara que cayeron en el rango HSV (0.0 = ninguno, 1.0 = todos) */
    private fun fraccionEnRango(mascara: Mat): Double {
        val pixelesEnRango: Int = Core.countNonZero(mascara)
        val pixelesTotales: Int = mascara.rows() * mascara.cols()
        // toDouble(): Int / Int es división entera y daría 0.
        return pixelesEnRango.toDouble() / pixelesTotales
    }

    private fun rectDentroDeImagen(r: Recuadro, ancho: Int, alto: Int): Rect {
        val x1 = r.x1.toInt().coerceIn(0, ancho - 1)
        val y1 = r.y1.toInt().coerceIn(0, alto - 1)
        val x2 = r.x2.toInt().coerceIn(x1 + 1, ancho)
        val y2 = r.y2.toInt().coerceIn(y1 + 1, alto)
        return Rect(x1, y1, x2 - x1, y2 - y1)
    }

    fun medir(bitmap: Bitmap, recuadro: Recuadro, hsvMin: DoubleArray, hsvMax: DoubleArray): MedidaColor {
        val rgb: Mat = bitmap.aMatRgb()
        val roi = Mat(rgb, rectDentroDeImagen(recuadro, bitmap.width, bitmap.height))
        val hsv = Mat()
        val mascara = Mat()
        try {

            Imgproc.cvtColor(roi, hsv, Imgproc.COLOR_RGB2HSV)

            Core.inRange(hsv, Scalar(hsvMin), Scalar(hsvMax), mascara)

            val fraccion: Double = fraccionEnRango(mascara)
            val brillo: Double = Core.mean(hsv).`val`[2] //
            return MedidaColor(fraccion, brillo)
        } finally {
            mascara.release()
            hsv.release()
            roi.release()
            rgb.release()
        }
    }

}