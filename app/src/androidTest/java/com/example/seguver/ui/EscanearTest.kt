package com.example.seguver.ui

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.seguver.SeguVerApp
import com.example.seguver.ui.escanear.EscanearViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El recorrido del QR contra el catálogo real (la base de la app instalada), sin cámara: se le pasa el texto del QR.
 * No cambia el catálogo: un QR impreso solo dice qué punto abrir.
 */
@RunWith(AndroidJUnit4::class)
class EscanearTest {

    private val app = ApplicationProvider.getApplicationContext<SeguVerApp>()
    private val catalogo = app.catalogo

    // Texto real del QR impreso 6 (QRs.pdf).
    private val qrImpreso6 = """{"id":6,"items":[{"categoria":"BIE","cantidad":1},{"categoria":"EXTINTOR","cantidad":1},{"categoria":"SALIDA","cantidad":1}]}"""

    // Los ViewModel se crean y se usan en el hilo principal, como en la app.
    private fun <T> enMain(accion: () -> T): T = runBlocking { withContext(Dispatchers.Main) { accion() } }

    private suspend fun EscanearViewModel.esperarLeido() = withTimeout(5_000) { leido.first { it != null } }

    @Test
    fun elQrImpresoAbreElPuntoDeLaSemillaConEseId() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo, app.codigoPorIdQr) }
        enMain { vm.procesar(qrImpreso6) }
        assertEquals("PB-01", vm.esperarLeido())
    }

    @Test
    fun unIdQueNoEstaEnLaSemillaAvisaYNoAbreNada() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo, app.codigoPorIdQr) }
        enMain { vm.procesar("""{"id":99,"items":[]}""") }
        delay(500)
        assertNull(vm.leido.value)
        assertEquals("El QR 99 no corresponde a ningún punto.", vm.aviso.value)
    }

    @Test
    fun unQrQueNoEsDeUnPuntoAvisaYNoAbreNada() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo, app.codigoPorIdQr) }
        enMain { vm.procesar("https://ejemplo.com") }
        delay(500)
        assertNull(vm.leido.value)
        assertTrue(vm.aviso.value != null)
    }

    @Test
    fun trasAbrirElPuntoNoSeVuelveALeerElMismoQr() = runBlocking {
        val vm = enMain { EscanearViewModel(catalogo, app.codigoPorIdQr) }
        enMain { vm.procesar(qrImpreso6) }
        vm.esperarLeido()
        // La pantalla llama a navegado() al navegar, y la cámara sigue mandando cuadros con el mismo QR un momento.
        enMain { vm.navegado(); vm.procesar(qrImpreso6) }
        delay(500)
        assertNull("abriría el punto una segunda vez", vm.leido.value)
    }
}
