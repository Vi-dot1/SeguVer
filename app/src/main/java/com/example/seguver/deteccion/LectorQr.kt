package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.objdetect.QRCodeDetector
import org.opencv.objdetect.QRCodeDetectorAruco

/**
 * Lee el texto de un QR con los dos lectores de OpenCV. El clásico (QRCodeDetector) falla con algunos QR nítidos
 * según el tamaño en que aparecen (probado con los QR de prueba: PB-02 no se leía a ningún tamaño mayor que 3 px
 * por módulo); el basado en ArUco los lee todos, así que se usa cuando el clásico no devuelve nada.
 */
class LectorQr {
    private val clasico = QRCodeDetector()
    private val aruco = QRCodeDetectorAruco()

    /** El texto del QR, o null si no hay ninguno legible en la imagen. Qué significa el texto lo decide PuntoControl.desdeJson. */
    fun leer(bitmap: Bitmap): String? {
        val rgb = bitmap.aMatRgb()
        try {
            return clasico.detectAndDecode(rgb).ifEmpty { aruco.detectAndDecode(rgb) }.ifEmpty { null }
        } finally {
            rgb.release()
        }
    }
}
