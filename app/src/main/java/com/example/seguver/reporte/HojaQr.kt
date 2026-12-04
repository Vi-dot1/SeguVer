package com.example.seguver.reporte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.example.seguver.datos.PuntoControl

/**
 * El QR con el código, el nombre y la ubicación del punto debajo, para imprimirlo y pegarlo en la pared:
 * quien lo ve sabe qué punto es sin escanearlo.
 */
fun hojaQr(qr: Bitmap, punto: PuntoControl): Bitmap {
    val alto = qr.height + PIE
    val hoja = createBitmap(qr.width, alto)
    val canvas = Canvas(hoja)
    canvas.drawColor(Color.WHITE)
    canvas.drawBitmap(qr, 0f, 0f, null)
    val centro = qr.width / 2f
    val titulo = Paint().apply { textSize = 52f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; isAntiAlias = true }
    val detalle = Paint(titulo).apply { textSize = 34f; typeface = Typeface.DEFAULT; color = Color.DKGRAY }
    canvas.drawText(punto.codigo, centro, qr.height + 60f, titulo)
    canvas.drawText("${punto.nombre} · ${punto.ubicacion}", centro, qr.height + 110f, detalle)
    return hoja
}

private const val PIE = 140
