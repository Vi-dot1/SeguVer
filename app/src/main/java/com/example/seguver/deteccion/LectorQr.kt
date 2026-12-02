package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.objdetect.QRCodeDetector
import org.json.JSONObject

/**
 * Lee el texto de un QR usando el lector en OpenCV
 */
class LectorQr {
    private val detector = QRCodeDetector()

    /** JSON a partir del texto del QR,
     * o un QR vacio si no hay ninguno legible en la imagen.
     */
    fun leer(bitmap: Bitmap): JSONObject {
        val rgb = bitmap.aMatRgb()
        try {
            return JSONObject(
                detector.detectAndDecode(rgb).ifEmpty {""}
            )
        } finally {
            rgb.release()
        }
    }
}
