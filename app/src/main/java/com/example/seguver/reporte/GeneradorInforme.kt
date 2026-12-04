package com.example.seguver.reporte

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import com.example.seguver.datos.DatosInforme
import com.example.seguver.datos.FotoInforme
import com.example.seguver.datos.PuntoInforme
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.datos.requisito
import com.example.seguver.procesamiento.ElementoEvaluado
import com.example.seguver.ui.colores
import com.example.seguver.ui.fecha
import com.example.seguver.ui.hora
import com.example.seguver.ui.nombre
import com.example.seguver.ui.texto
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Arma el informe PDF de una auditoría con PdfDocument (viene con Android: sin librerías ni red).
 * Portada con el resumen de cumplimiento por zona; después, por cada punto, sus hallazgos y sus fotos anotadas.
 * Escribe en disco: llamarlo fuera del hilo principal.
 */
class GeneradorInforme(private val filesDir: File) {

    fun generar(datos: DatosInforme, generado: Long = System.currentTimeMillis()): File {
        val pdf = PdfDocument()
        try {
            val hoja = Hoja(pdf, "SeguVer · Informe de la auditoría #${datos.auditoriaId}")
            portada(hoja, datos, generado)
            for (punto in datos.puntos) seccionPunto(hoja, punto)
            hoja.terminar()
            val archivo = File(filesDir, "informes/informe-auditoria-${datos.auditoriaId}.pdf")
            archivo.parentFile?.mkdirs()
            archivo.outputStream().use { pdf.writeTo(it) }
            return archivo
        } finally {
            pdf.close()
        }
    }

    private fun portada(hoja: Hoja, datos: DatosInforme, generado: Long) {
        hoja.texto("Informe de auditoría", Estilo.TITULO)
        hoja.texto("Equipos contra incendios y de evacuación", Estilo.SECUNDARIO)
        hoja.espacio(10f)
        val fin = datos.fin?.let { "${fecha(it)} ${hora(it)}" } ?: "en curso"
        hoja.texto("Inicio: ${fecha(datos.inicio)} ${hora(datos.inicio)}    Cierre: $fin")
        hoja.texto("Generado: ${fecha(generado)} ${hora(generado)}    Puntos revisados: ${datos.puntos.size}")
        hoja.espacio(14f)

        hoja.texto("Resumen de cumplimiento", Estilo.SUBTITULO)
        val conteo = ResultadoInspeccion.entries.joinToString("    ") { r -> "${r.texto()}: ${datos.puntos.count { it.resultado == r }}" }
        hoja.texto(conteo)
        hoja.espacio(10f)

        resumenNormas(hoja, datos.puntos)

        hoja.texto("Por zona", Estilo.SUBTITULO)
        val columnas = floatArrayOf(0f, 60f, 220f, 300f, 345f, 440f)
        hoja.fila(columnas, listOf("Código", "Zona", "Ubicación", "Hora", "Resultado", "Hallazgos"), Estilo.NEGRITA)
        hoja.linea()
        for (p in datos.puntos) {
            val color = p.resultado.colores().fuerte.toArgb()
            hoja.fila(
                columnas,
                listOf(p.codigo, p.nombre, p.ubicacion, hora(p.cierre), p.resultado.texto(), "${p.hallazgos.size}"),
                Estilo.NORMAL,
                colorColumna = 4 to color,
            )
        }
        if (datos.puntos.isEmpty()) hoja.texto("Todavía no se inspeccionó ningún punto.", Estilo.SECUNDARIO)
    }

    /** Qué normas se cumplieron y cuáles no, con lo que exige cada regla que falló y en qué puntos. */
    private fun resumenNormas(hoja: Hoja, puntos: List<PuntoInforme>) {
        val normas = cumplimientoPorNorma(puntos)
        if (normas.isEmpty()) return
        hoja.texto("Cumplimiento por norma", Estilo.SUBTITULO)
        for (n in normas) {
            val equipos = n.categorias.joinToString(", ") { it.nombre().lowercase() }
            val estado = if (n.cumple) {
                "CUMPLE en ${n.evaluadaEn.size} ${puntos(n.evaluadaEn.size)}"
            } else {
                "NO CUMPLE en ${n.puntosQueFallan} de ${n.evaluadaEn.size} ${puntos(n.evaluadaEn.size)}"
            }
            hoja.texto("${n.norma} ($equipos): $estado", Estilo.NEGRITA, if (n.cumple) VERDE else ROJO)
            for (i in n.incumplimientos) {
                hoja.texto("• ${i.regla.descripcion} — en ${i.codigos.joinToString(", ")}")
                hoja.texto("   Exige: ${i.regla.requisito}", Estilo.SECUNDARIO)
            }
        }
        val noVerificadas = reglasNoVerificadas(puntos)
        if (noVerificadas.isNotEmpty()) {
            hoja.espacio(4f)
            hoja.texto(
                "No lo verifica la app (requiere revisión a mano): " + noVerificadas.joinToString("; ") { "${it.descripcion.lowercase()} (${it.norma})" } + ".",
                Estilo.SECUNDARIO,
            )
        }
        hoja.espacio(10f)
    }

    private fun puntos(n: Int) = if (n == 1) "punto" else "puntos"

    private fun seccionPunto(hoja: Hoja, punto: PuntoInforme) {
        hoja.nuevaPagina()
        hoja.texto("${punto.codigo} · ${punto.nombre}", Estilo.TITULO)
        hoja.texto(
            "${punto.ubicacion} · ${fecha(punto.inicio)} de ${hora(punto.inicio)} a ${hora(punto.cierre)}",
            Estilo.SECUNDARIO,
        )
        hoja.texto("Resultado: ${punto.resultado.texto()}", Estilo.SUBTITULO, punto.resultado.colores().fuerte.toArgb())
        hoja.espacio(6f)

        // Las fotos se numeran en el orden en que se tomaron; los hallazgos citan ese número.
        val numero = punto.fotos.withIndex().associate { (i, f) -> f.id to i + 1 }
        hoja.texto("Hallazgos", Estilo.SUBTITULO)
        if (punto.hallazgos.isEmpty()) hoja.texto("Sin hallazgos: el punto cumple con lo esperado.")
        for (h in punto.hallazgos) {
            val evidencia = h.capturaId?.let { "evidencia: foto ${numero[it]}" } ?: "no se vio en ninguna foto"
            hoja.texto("• [${h.regla.criticidad.name}] ${h.regla.descripcion} — ${h.regla.norma} · $evidencia")
            hoja.texto("   Qué exige la norma: ${h.regla.requisito}", Estilo.SECUNDARIO)
        }
        hoja.espacio(10f)

        hoja.texto("Evidencia fotográfica", Estilo.SUBTITULO)
        hoja.texto("Rojo: incumple · Verde: cumple · Naranja: obstáculo · Amarillo: letrero u otro", Estilo.SECUNDARIO)
        for (foto in punto.fotos) fotoAnotada(hoja, foto, numero.getValue(foto.id))
    }

    private fun fotoAnotada(hoja: Hoja, foto: FotoInforme, numero: Int) {
        val escala = minOf(Hoja.ANCHO_UTIL / foto.ancho, ALTO_FOTO / foto.alto)
        val ancho = foto.ancho * escala
        val alto = foto.alto * escala
        hoja.reservar(alto + 30f)
        val destino = RectF(Hoja.MARGEN, hoja.y, Hoja.MARGEN + ancho, hoja.y + alto)
        val imagen = BitmapFactory.decodeFile(File(filesDir, foto.ruta).path)
        if (imagen == null) {
            hoja.texto("Foto $numero no disponible (${foto.ruta})", Estilo.SECUNDARIO)
            return
        }
        hoja.canvas.drawBitmap(imagen, null, destino, null)
        imagen.recycle()
        // Los recuadros están en píxeles de la foto original (ancho × alto): se escalan igual que la imagen.
        for (e in foto.elementos) recuadro(hoja.canvas, e, destino, escala)
        hoja.y += alto + 4f
        val segundos = SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("es")).format(Date(foto.fechaHora))
        val equipos = foto.elementos.count { it.deteccion.clase.categoria != null }
        hoja.texto("Foto $numero · $segundos · $equipos ${if (equipos == 1) "equipo detectado" else "equipos detectados"}", Estilo.SECUNDARIO)
        hoja.espacio(8f)
    }

    private fun recuadro(canvas: Canvas, e: ElementoEvaluado, foto: RectF, escala: Float) {
        val r = e.deteccion.recuadro
        val rect = RectF(
            foto.left + r.x1.toFloat() * escala, foto.top + r.y1.toFloat() * escala,
            foto.left + r.x2.toFloat() * escala, foto.top + r.y2.toFloat() * escala,
        )
        val clase = e.deteccion.clase
        val color = when {
            clase.esObstaculo -> NARANJA
            clase.categoria == null -> AMARILLO
            e.incumple -> ROJO
            else -> VERDE
        }
        // La zona de obstrucción se rellena para que se vea qué parte del paso tapa el obstáculo.
        if (clase.esObstaculo) canvas.drawRect(rect, Paint().apply { this.color = color; alpha = 70 })
        canvas.drawRect(rect, Paint().apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 1.6f })
        val etiqueta = etiquetaDe(e) ?: return
        val pincel = Paint(Estilo.ETIQUETA.paint).apply { this.color = android.graphics.Color.WHITE }
        val fondo = Paint().apply { this.color = color }
        val ancho = pincel.measureText(etiqueta) + 6f
        val arriba = maxOf(foto.top, rect.top - 11f)
        canvas.drawRect(rect.left, arriba, rect.left + ancho, arriba + 11f, fondo)
        canvas.drawText(etiqueta, rect.left + 3f, arriba + 8.5f, pincel)
    }

    /** "Extintor 92 % · OBSTRUIDO"; null para letreros y otras clases que no son equipos ni obstáculos. */
    private fun etiquetaDe(e: ElementoEvaluado): String? {
        val clase = e.deteccion.clase
        val porcentaje = "${(e.deteccion.confianza * 100).toInt()} %"
        if (clase.esObstaculo) return "Obstáculo $porcentaje"
        val categoria = clase.categoria ?: return null
        val partes = mutableListOf("${categoria.nombre()} $porcentaje")
        if (e.obstruido) partes += "OBSTRUIDO"
        if (e.pilotoEncendido == false) partes += "PILOTO APAGADO"
        if (e.senalizado == false) partes += "SIN SEÑAL"
        return partes.joinToString(" · ")
    }

    private companion object {
        const val ALTO_FOTO = 300f
        val ROJO = 0xFFD92D20.toInt()
        val VERDE = 0xFF12B76A.toInt()
        val NARANJA = 0xFFF79009.toInt()
        val AMARILLO = 0xFFEAAA08.toInt()
    }
}
