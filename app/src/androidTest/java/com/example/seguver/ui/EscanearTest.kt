package com.example.seguver.ui

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.seguver.SeguVerApp
import com.example.seguver.datos.PuntoControl
import com.example.seguver.ui.escanear.EscanearViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El recorrido del QR contra el catálogo real (la base de la app instalada), sin cámara: se le pasa el texto del QR.
 * Usa el punto PB-01 de la semilla y lo deja como estaba.
 */
@RunWith(AndroidJUnit4::class)
class EscanearTest {

    private val catalogo = ApplicationProvider.getApplicationContext<SeguVerApp>().catalogo
    private lateinit var guardado: PuntoControl

    // El QR viejo que quedó pegado en la pared: una unidad más de cada equipo que lo guardado.
    private val viejo get() = guardado.copy(equipos = guardado.equipos.map { it.copy(cantidad = it.cantidad + 1) })

    @Before
    fun leerPunto() = runBlocking { guardado = checkNotNull(catalogo.punto("PB-01")) }

    @After
    fun restaurar() = runBlocking { catalogo.guardar(guardado); Unit }

    // Los ViewModel se crean y se usan en el hilo principal, como en la app.
    private fun <T> enMain(accion: () -> T): T = runBlocking { withContext(Dispatchers.Main) { accion() } }

    private suspend fun EscanearViewModel.esperarLeido() = withTimeout(5_000) { leido.first { it != null } }

    @Test
    fun unQrIgualAlGuardadoAbreElPuntoSinPreguntar() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo) }
        enMain { vm.procesar(guardado.aJson()) }
        assertEquals("PB-01", vm.esperarLeido())
        assertNull(vm.conflicto.value)
    }

    @Test
    fun unQrDistintoPreguntaYUsarLoGuardadoNoTocaElCatalogo() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo) }
        enMain { vm.procesar(viejo.aJson()) }
        val conflicto = checkNotNull(withTimeout(5_000) { vm.conflicto.first { it != null } })
        assertTrue(conflicto.qr.mismosDatos(viejo))
        assertTrue(conflicto.guardado.mismosDatos(guardado))
        assertNull("no debe abrir el punto antes de que el auditor elija", vm.leido.value)

        enMain { vm.usarGuardado() }
        assertEquals("PB-01", vm.esperarLeido())
        assertTrue(checkNotNull(catalogo.punto("PB-01")).mismosDatos(guardado))
    }

    @Test
    fun unQrDistintoYUsarElQrActualizaElCatalogo() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo) }
        enMain { vm.procesar(viejo.aJson()) }
        withTimeout(5_000) { vm.conflicto.first { it != null } }
        enMain { vm.usarQr() }
        vm.esperarLeido()
        assertTrue(checkNotNull(catalogo.punto("PB-01")).mismosDatos(viejo))
    }

    @Test
    fun trasAbrirElPuntoNoSeVuelveALeerElMismoQr() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo) }
        enMain { vm.procesar(guardado.aJson()) }
        vm.esperarLeido()
        // La pantalla llama a navegado() al navegar, y la cámara sigue mandando cuadros con el mismo QR un momento.
        enMain { vm.navegado(); vm.procesar(guardado.aJson()) }
        delay(500)
        assertNull("abriría el punto una segunda vez", vm.leido.value)
    }
}
