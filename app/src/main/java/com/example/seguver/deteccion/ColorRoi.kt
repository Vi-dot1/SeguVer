package com.example.seguver.deteccion

import android.graphics.Bitmap
import com.example.seguver.procesamiento.Umbrales
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

/** fraccionEnRango: parte de la ROI con el color del piloto (0..1). brilloMedio: V medio de HSV (0..255). */
data class MedidaColor(val fraccionEnRango: Double, val brilloMedio: Double)

/** Mide el color de una región de la foto. Solo extrae números; la decisión está en procesamiento.LuzPiloto. */
object ColorRoi {

    fun medir(bitmap: Bitmap, recuadro: Recuadro): MedidaColor {
        val rgb = bitmap.aMatRgb()
        val roi = Mat(rgb, rectDentroDeImagen(recuadro, bitmap.width, bitmap.height)) // vista, no copia
        val hsv = Mat()
        val mascara = Mat()
        try {
            Imgproc.cvtColor(roi, hsv, Imgproc.COLOR_RGB2HSV)
            // Un piloto rojo necesitaría dos rangos (H 0-10 y 170-179) unidos con Core.bitwise_or.
            Core.inRange(hsv, Scalar(Umbrales.PILOTO_HSV_MIN), Scalar(Umbrales.PILOTO_HSV_MAX), mascara)
            val fraccion = Core.countNonZero(mascara).toDouble() / (roi.rows() * roi.cols())
            val brillo = Core.mean(hsv).`val`[2] // canal 2 = V
            return MedidaColor(fraccion, brillo)
        } finally {
            mascara.release()
            hsv.release()
            roi.release()
            rgb.release()
        }
    }

    /** Un recuadro de YOLO puede salirse unos píxeles de la imagen, y OpenCV falla si la ROI se sale. */
    private fun rectDentroDeImagen(r: Recuadro, ancho: Int, alto: Int): Rect {
        val x1 = r.x1.toInt().coerceIn(0, ancho - 1)
        val y1 = r.y1.toInt().coerceIn(0, alto - 1)
        val x2 = r.x2.toInt().coerceIn(x1 + 1, ancho)
        val y2 = r.y2.toInt().coerceIn(y1 + 1, alto)
        return Rect(x1, y1, x2 - x1, y2 - y1)
    }
}
