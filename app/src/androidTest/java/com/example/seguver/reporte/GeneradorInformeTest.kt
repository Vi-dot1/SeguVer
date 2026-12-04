package com.example.seguver.reporte

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.seguver.conciliacion.CapturaEvaluada
import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.AuditoriaRepositorio
import com.example.seguver.datos.CapturaGuardada
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import com.example.seguver.procesamiento.ElementoEvaluado
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Guarda un punto en una base en memoria, genera su informe y lo abre con PdfRenderer (el visor de PDF de Android). */
@RunWith(AndroidJUnit4::class)
class GeneradorInformeTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val carpeta = File(context.cacheDir, "informe-test")
    private lateinit var bd: SeguVerBD
    private lateinit var repo: AuditoriaRepositorio

    private val punto = PuntoControl(
        "CE-01", "Control de Estudios",
        listOf(
            EquipoEsperado(1, Categoria.LUZ_EMERGENCIA, cantidad = 1, requiereSenalizacion = false),
            EquipoEsperado(2, Categoria.ALARMA, cantidad = 1, requiereSenalizacion = false),
        ),
    )

    @Before
    fun crear() {
        carpeta.deleteRecursively()
        bd = Room.inMemoryDatabaseBuilder(context, SeguVerBD::class.java).build()
        repo = AuditoriaRepositorio(bd, carpeta, CatalogoRepositorio(bd, carpeta))
    }

    @After
    fun cerrarBase() = bd.close()

    /** Copia una foto de los assets de prueba a la carpeta de capturas y devuelve su ruta relativa. */
    private fun foto(): Pair<String, Bitmap> {
        val imagen = InstrumentationRegistry.getInstrumentation().context.assets
            .open("luz_piloto_encendido.jpg").use { BitmapFactory.decodeStream(it) }
        val ruta = "capturas/luz.jpg"
        File(carpeta, ruta).apply { parentFile?.mkdirs() }.outputStream().use { imagen.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return ruta to imagen
    }

    @Test
    fun generaPortadaYUnaPaginaPorPuntoConLaFotoAnotada() = runBlocking {
        val (ruta, imagen) = foto()
        val w = imagen.width.toDouble()
        val h = imagen.height.toDouble()
        // Luz con el piloto apagado, un obstáculo delante y sin pulsador: dos hallazgos (uno con foto, la ausencia sin foto).
        val luz = ElementoEvaluado(
            Deteccion(ClaseDeteccion.LUZ_EMERGENCIA, 0.9f, Recuadro(w * 0.3, h * 0.2, w * 0.7, h * 0.65)),
            visibilidad = null, obstruido = false, fraccionPiloto = 0.0, pilotoEncendido = false, senalizado = null,
        )
        val obstaculo = ElementoEvaluado(
            Deteccion(ClaseDeteccion.OBSTACULO, 0.8f, Recuadro(w * 0.25, h * 0.45, w * 0.55, h * 0.9)),
            visibilidad = null, obstruido = false, fraccionPiloto = null, pilotoEncendido = null, senalizado = null,
        )
        val captura = CapturaGuardada(1, ruta, imagen.width, imagen.height, listOf(luz, obstaculo))
        val conciliacion = Conciliacion.conciliar(punto.equipos, listOf(CapturaEvaluada(1, captura.elementos)))
        val id = repo.nueva()
        repo.guardarPunto(id, punto, MetodoAcceso.QR, System.currentTimeMillis() - 60_000, listOf(captura), conciliacion)

        val datos = repo.datosInforme(id)!!
        assertEquals(setOf(ReglaHallazgo.LUZ_PILOTO_APAGADO, ReglaHallazgo.ALARMA_AUSENTE), datos.puntos.single().hallazgos.map { it.regla }.toSet())
        assertEquals(2, datos.puntos.single().fotos.single().elementos.size)

        val pdf = GeneradorInforme(carpeta).generar(datos)
        assertEquals("%PDF", pdf.inputStream().use { String(ByteArray(4).also { b -> it.read(b) }) })
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { visor ->
                assertEquals(2, visor.pageCount)
                // Deja cada página en PNG para mirarla: adb shell run-as com.example.seguver ls cache/informe-test
                for (i in 0 until visor.pageCount) visor.openPage(i).use { pagina ->
                    val png = Bitmap.createBitmap(pagina.width * 2, pagina.height * 2, Bitmap.Config.ARGB_8888)
                    png.eraseColor(Color.WHITE)
                    pagina.render(png, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    File(carpeta, "pagina-${i + 1}.png").outputStream().use { png.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }
}
