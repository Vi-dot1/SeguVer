package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.objdetect.QRCodeDetector
import org.opencv.objdetect.QRCodeDetectorAruco

/**
 * Lee el texto de un QR con los dos lectores de OpenCV.
 * El clásico (QRCodeDetector) falla con algunos QR nítidos
 * según el tamaño en que aparecen
 * (probado con los QR de prueba: PB-02 no se leía a ningún tamaño mayor que 3 px por módulo);
 *
 *  y el basado en ArUco los lee todos, así que se usa cuando el clásico no devuelve nada.
 *
 * Los QR impresos del campus están invertidos (claro sobre negro) y ninguno de los dos lectores
 * los encuentra así: si no aparece nada, se prueba otra vez con la imagen invertida
 * (probado con QRs.pdf: 0 de 10 sin invertir, 10 de 10 invertida).
 */
class LectorQr {
    private val clasico = QRCodeDetector()
    private val aruco = QRCodeDetectorAruco()

    /**
     * El texto del QR, o null si no hay ninguno legible en la imagen.
     * Qué significa el texto lo decide PuntoControl.desdeJson.
     */
    fun leer(bitmap: Bitmap): String? {
        val rgb = bitmap.aMatRgb()
        val invertida = Mat()
        try {
            leerCon(rgb)?.let { return it }
            Core.bitwise_not(rgb, invertida)
            return leerCon(invertida)
        } finally {
            rgb.release()
            invertida.release()
        }
    }

    private fun leerCon(imagen: Mat): String? =
        clasico.detectAndDecode(imagen).ifEmpty { aruco.detectAndDecode(imagen) }.ifEmpty { null }
}
