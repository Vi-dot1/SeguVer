package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.objdetect.QRCodeDetector

/** Lee el texto de un QR. No interpreta el JSON: eso le toca a quien use el texto. */
class LectorQr {
    private val detector = QRCodeDetector()

    /** Texto del QR, o null si no hay ninguno legible en la imagen. */
    fun leer(bitmap: Bitmap): String? {
        val rgb = bitmap.aMatRgb()
        try {
            return detector.detectAndDecode(rgb).ifEmpty { null }
        } finally {
            rgb.release()
        }
    }
}
