package com.example.seguver.deteccion

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/**
 * Devuelve un Mat RGB nuevo; quien lo recibe debe llamar release(), porque vive en memoria nativa
 * y el recolector de basura de Java no ve su tamaño. El Bitmap debe ser ARGB_8888.
 * bitmapToMat entrega RGBA (4 canales); YOLO espera RGB (3).
 */
internal fun Bitmap.aMatRgb(): Mat {
    val rgba = Mat()
    Utils.bitmapToMat(this, rgba)
    val rgb = Mat()
    Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
    rgba.release()
    return rgb
}
