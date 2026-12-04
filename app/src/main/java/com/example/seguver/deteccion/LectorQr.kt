package com.example.seguver.deteccion

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.QRCodeDetector
import org.opencv.objdetect.QRCodeDetectorAruco
import org.opencv.objdetect.QRCodeEncoder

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

/**
 * Dibuja el QR de `texto` con el codificador de OpenCV (sin librerías ni red): un Bitmap cuadrado de `lado` píxeles,
 * con 4 módulos de margen blanco, que es lo que piden los lectores para encontrar el código.
 */
fun generarQr(texto: String, lado: Int = 800): Bitmap {
    val modulos = Mat()
    val conMargen = Mat()
    val grande = Mat()
    try {
        // Sale con 1 píxel por módulo, en gris (0 = negro, 255 = blanco).
        QRCodeEncoder.create().encode(texto, modulos)
        Core.copyMakeBorder(modulos, conMargen, MARGEN, MARGEN, MARGEN, MARGEN, Core.BORDER_CONSTANT, Scalar(255.0))
        // INTER_NEAREST agranda cada módulo sin difuminar los bordes.
        Imgproc.resize(conMargen, grande, Size(lado.toDouble(), lado.toDouble()), 0.0, 0.0, Imgproc.INTER_NEAREST)
        val bitmap = createBitmap(lado, lado)
        Utils.matToBitmap(grande, bitmap)
        return bitmap
    } finally {
        modulos.release()
        conMargen.release()
        grande.release()
    }
}

private const val MARGEN = 4
