package com.example.seguver.deteccion

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.seguver.datos.ClaseDeteccion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader

/**
 * Prueba la parte con OpenCV en un teléfono o emulador (en la JVM no carga): ./gradlew connectedAndroidTest
 *
 * Usa el modelo de app/src/main/assets/modelo/ y las fotos de app/src/androidTest/assets/.
 * qr_prueba.png y sin_equipos.jpg todavía no existen: esos tests se saltan en vez de fallar.
 */
@RunWith(AndroidJUnit4::class)
class DeteccionTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun cargarOpenCV() {
            check(OpenCVLoader.initLocal())
        }
    }

    private val instrumentacion = InstrumentationRegistry.getInstrumentation()
    private val contextoApp = instrumentacion.targetContext // assets de la app (el modelo)
    private val contextoTest = instrumentacion.context // assets de androidTest (las fotos)

    private fun existe(contexto: Context, ruta: String) =
        runCatching { contexto.assets.open(ruta).close() }.isSuccess

    private fun foto(nombre: String) =
        contextoTest.assets.open(nombre).use { BitmapFactory.decodeStream(it) }

    private val detector by lazy { DetectorYolo(contextoApp) }

    @Test
    fun leeElQr() {
        assumeTrue(existe(contextoTest, "qr_prueba.png"))
        assertNotNull(LectorQr().leer(foto("qr_prueba.png")))
    }

    @Test
    fun detectaLaMangueraDeFrente() {
        val detecciones = detector.detectar(foto("manguera_frontal.png"))
        assertTrue(detecciones.any { it.clase == ClaseDeteccion.BIE })
    }

    @Test
    fun detectaLaMangueraDeLejos() {
        // Solo se detecta con relleno con barras: estirada daba 0.10 de confianza.
        val detecciones = detector.detectar(foto("manguera_lejos.png"))
        assertTrue(detecciones.any { it.clase == ClaseDeteccion.BIE })
    }

    @Test
    fun sinEquiposNoDetectaNada() {
        assumeTrue(existe(contextoTest, "sin_equipos.jpg"))
        assertEquals(emptyList<Deteccion>(), detector.detectar(foto("sin_equipos.jpg")))
    }
}
