package com.example.seguver.datos

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.seguver.conciliacion.CapturaEvaluada
import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import com.example.seguver.procesamiento.ElementoEvaluado
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Corre en el teléfono o el emulador: Room necesita SQLite de Android. La base vive en memoria y se borra al terminar. */
@RunWith(AndroidJUnit4::class)
class AuditoriaRepositorioTest {

    private lateinit var bd: SeguVerBD
    private lateinit var repo: AuditoriaRepositorio

    private val punto = PuntoControl(
        "CE-01", "Control de Estudios",
        listOf(
            EquipoEsperado(1, Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
            EquipoEsperado(2, Categoria.ALARMA, cantidad = 1, requiereSenalizacion = false),
        ),
    )

    private fun extintor(senalizado: Boolean) = ElementoEvaluado(
        Deteccion(com.example.seguver.datos.ClaseDeteccion.EXTINTOR, 0.9f, Recuadro(10.0, 10.0, 58.0, 110.0)),
        visibilidad = 0.95, obstruido = false, fraccionPiloto = null, pilotoEncendido = null, senalizado = senalizado,
    )

    private fun captura(id: Long, vararg e: ElementoEvaluado) = CapturaGuardada(id, "capturas/prueba-$id.jpg", 640, 480, e.toList())

    private suspend fun guardar(auditoriaId: Long, vararg capturas: CapturaGuardada) {
        val conciliacion = Conciliacion.conciliar(punto.equipos, capturas.map { CapturaEvaluada(it.id, it.elementos) })
        repo.guardarPunto(auditoriaId, punto, MetodoAcceso.QR, 0, capturas.toList(), conciliacion)
    }

    @Before
    fun crear() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        bd = Room.inMemoryDatabaseBuilder(context, SeguVerBD::class.java).build()
        repo = AuditoriaRepositorio(bd, context.cacheDir, CatalogoRepositorio(bd, context.cacheDir))
    }

    @After
    fun cerrarBase() = bd.close()

    @Test
    fun guardarUnPuntoArmaElCatalogoYElResumen() = runBlocking {
        val id = repo.nueva()
        // Extintor sin letrero y sin pulsador: dos hallazgos.
        guardar(id, captura(1, extintor(senalizado = false)))

        val auditoria = repo.auditoria(id).first()!!
        val resumen = auditoria.puntos.single()
        assertEquals("CE-01", resumen.codigo)
        assertEquals(ResultadoInspeccion.NO_CONFORME, resumen.resultado)
        assertEquals(setOf(ReglaHallazgo.EXTINTOR_SIN_SENAL, ReglaHallazgo.ALARMA_AUSENTE), resumen.reglas.toSet())
        assertEquals(2, bd.auditorias().inventario(bd.auditorias().punto("CE-01")!!.id).size)
    }

    @Test
    fun repetirUnPuntoLoReemplazaSinDuplicarElCatalogo() = runBlocking {
        val id = repo.nueva()
        guardar(id, captura(1, extintor(senalizado = false)))
        guardar(id, captura(1, extintor(senalizado = true)))

        val resumen = repo.auditoria(id).first()!!.puntos.single()
        assertEquals(listOf(ReglaHallazgo.ALARMA_AUSENTE), resumen.reglas)
        assertEquals(2, bd.auditorias().inventario(bd.auditorias().punto("CE-01")!!.id).size)
    }

    @Test
    fun laAusenciaNoTieneFotoYLaCondicionSi() = runBlocking {
        val id = repo.nueva()
        guardar(id, captura(1), captura(2, extintor(senalizado = false)))

        val filas = bd.query("SELECT regla, captura_evidencia_id FROM hallazgo ORDER BY regla", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), if (c.isNull(1)) null else c.getLong(1)) }
        }
        assertEquals(null, filas["ALARMA_AUSENTE"])
        assertTrue(filas["EXTINTOR_SIN_SENAL"] != null)
    }

    @Test
    fun guardarDosVecesLasMismasFotosNoLasBorra() = runBlocking {
        // Un doble toque en «Guardar punto»: la segunda vez las fotos de la primera son "viejas" y a la vez las nuevas.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val foto = java.io.File(context.cacheDir, "capturas/prueba-1.jpg").apply { parentFile?.mkdirs(); writeText("jpg") }
        val id = repo.nueva()
        guardar(id, captura(1, extintor(senalizado = true)))
        guardar(id, captura(1, extintor(senalizado = true)))
        assertTrue(foto.exists())
    }

    @Test
    fun cerrarMarcaLaAuditoria() = runBlocking {
        val id = repo.nueva()
        repo.cerrar(id)
        assertTrue(repo.auditoria(id).first()!!.cerrada)
    }
}
