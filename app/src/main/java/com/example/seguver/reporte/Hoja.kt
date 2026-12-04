package com.example.seguver.reporte

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument

/** Tamaños de letra del informe, en puntos (1/72 de pulgada, la unidad de PdfDocument). */
enum class Estilo(tamano: Float, negrita: Boolean, color: Int = 0xFF111827.toInt()) {
    TITULO(18f, true),
    SUBTITULO(12.5f, true),
    NORMAL(10f, false),
    NEGRITA(10f, true),
    SECUNDARIO(9f, false, 0xFF6B7280.toInt()),
    ETIQUETA(7f, true);

    val paint = Paint().apply {
        textSize = tamano
        typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        this.color = color
        isAntiAlias = true
    }
    val alto get() = paint.textSize * 1.45f
}

/**
 * Escribe de arriba hacia abajo en páginas A4: lleva la página actual y la altura (y) por la que va,
 * y abre una página nueva cuando lo siguiente no cabe.
 */
class Hoja(private val pdf: PdfDocument, private val pie: String) {

    private var numero = 0
    private var pagina: PdfDocument.Page = abrir()
    val canvas: Canvas get() = pagina.canvas
    var y = MARGEN

    private fun abrir(): PdfDocument.Page {
        numero++
        return pdf.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numero).create())
    }

    private fun cerrar() {
        val p = Estilo.SECUNDARIO.paint
        canvas.drawText("$pie · página $numero", MARGEN, ALTO - MARGEN / 2, p)
        pdf.finishPage(pagina)
    }

    fun nuevaPagina() {
        cerrar()
        pagina = abrir()
        y = MARGEN
    }

    /** Si no quedan `alto` puntos en esta página, sigue en la próxima. */
    fun reservar(alto: Float) {
        if (y + alto > ALTO - MARGEN) nuevaPagina()
    }

    fun espacio(alto: Float) {
        y += alto
    }

    /** Escribe el texto partiéndolo en renglones que entren en el ancho útil. */
    fun texto(texto: String, estilo: Estilo = Estilo.NORMAL, color: Int? = null) {
        val paint = if (color == null) estilo.paint else Paint(estilo.paint).apply { this.color = color }
        for (renglon in renglones(texto, paint, ANCHO_UTIL)) {
            reservar(estilo.alto)
            y += estilo.alto
            canvas.drawText(renglon, MARGEN, y - estilo.alto * 0.3f, paint)
        }
    }

    /** Una fila de tabla: cada celda empieza en su columna (x relativa al margen) y se corta si no entra. */
    fun fila(columnas: FloatArray, celdas: List<String>, estilo: Estilo, colorColumna: Pair<Int, Int>? = null) {
        reservar(estilo.alto)
        y += estilo.alto
        for ((i, celda) in celdas.withIndex()) {
            val paint = if (colorColumna?.first == i) Paint(estilo.paint).apply { color = colorColumna.second } else estilo.paint
            val ancho = (columnas.getOrNull(i + 1) ?: ANCHO_UTIL) - columnas[i] - 6f
            canvas.drawText(recortar(celda, paint, ancho), MARGEN + columnas[i], y - estilo.alto * 0.3f, paint)
        }
    }

    fun linea() {
        canvas.drawLine(MARGEN, y + 2f, MARGEN + ANCHO_UTIL, y + 2f, Estilo.SECUNDARIO.paint)
        y += 4f
    }

    fun terminar() = cerrar()

    companion object {
        // A4 en puntos.
        const val ANCHO = 595
        const val ALTO = 842
        const val MARGEN = 40f
        const val ANCHO_UTIL = ANCHO - 2 * MARGEN
    }
}

private fun renglones(texto: String, paint: Paint, ancho: Float): List<String> {
    val resultado = mutableListOf<String>()
    var actual = ""
    for (palabra in texto.split(" ")) {
        val prueba = if (actual.isEmpty()) palabra else "$actual $palabra"
        if (paint.measureText(prueba) <= ancho || actual.isEmpty()) {
            actual = prueba
        } else {
            resultado += actual
            actual = palabra
        }
    }
    resultado += actual
    return resultado
}

private fun recortar(texto: String, paint: Paint, ancho: Float): String {
    if (paint.measureText(texto) <= ancho) return texto
    var corto = texto
    while (corto.isNotEmpty() && paint.measureText("$corto…") > ancho) corto = corto.dropLast(1)
    return "$corto…"
}
